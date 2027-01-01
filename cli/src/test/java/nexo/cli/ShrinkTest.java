package nexo.cli;

import com.google.gson.JsonParser;
import nexo.core.config.ConfigException;
import nexo.core.config.ConfigParser;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.*;
import java.nio.file.*;
import java.util.jar.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class ShrinkTest {
    @TempDir Path dir;

    private Path fixture(boolean csv) throws Exception {
        Path dependency = Path.of(CSVFormat.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var source = Files.writeString(dir.resolve("App.java"), """
                package sample;
                public class App {
                    public static void main(String[] args) throws Exception {
                        Task task = new Worker();
                        System.out.print(task.run());
                        System.out.print(Class.forName("sample.Plugin").getSimpleName());
                        System.out.print(java.util.ServiceLoader.load(Runnable.class).findFirst().get().getClass().getSimpleName());
                        System.out.print(App.class.getResourceAsStream("/data").read());
                        %s
                    }
                    public static class Service implements Runnable { public void run() {} }
                }
                interface Task { int run(); }
                class Worker implements Task {
                    java.util.List<GenericOnly> generic;
                    public int run() {
                        java.util.function.IntSupplier ref = this::byHandle;
                        return live() + ref.getAsInt();
                    }
                    private int byHandle() { return 0; }
                    private int live() { return 42; }
                    private void left() { right(); }
                    private void right() { left(); }
                    private void old() {}
                }
                class GenericOnly {}
                class Plugin {}
                class Kept {}
                class A { B field; }
                class B { A field; }
                """.formatted(csv ? """
                    try (var records = org.apache.commons.csv.CSVParser.parse("a,b", org.apache.commons.csv.CSVFormat.DEFAULT)) {
                        System.out.print(records.getRecords().get(0).get(1));
                    }
                    """ : ""));
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null,null,null,"--release","17",
                "-classpath",dependency.toString(),"-d",dir.toString(),source.toString()));
        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION,"1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS,"sample.App");
        var file = dir.resolve("app.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(file),manifest);
             var files = Files.list(dir.resolve("sample"))) {
            for (var path : files.sorted().toList()) {
                jar.putNextEntry(new JarEntry("sample/" + path.getFileName()));
                Files.copy(path, jar);
            }
            jar.putNextEntry(new JarEntry("META-INF/services/java.lang.Runnable"));
            jar.write("sample.App$Service\n".getBytes(UTF_8));
            jar.putNextEntry(new JarEntry("data"));
            jar.write(65);
            if (csv) try (var lib = new JarFile(dependency.toFile())) {
                for (var entry : lib.stream().filter(e -> e.getName().startsWith("org/")).toList()) {
                    jar.putNextEntry(new JarEntry(entry.getName()));
                    try (var in = lib.getInputStream(entry)) { in.transferTo(jar); }
                }
            }
        }
        return file;
    }

    private Path config(String shrink) throws IOException {
        return Files.writeString(dir.resolve("config.json"), """
                {"schemaVersion":1,"input":"app.jar","outputDir":"out","targetRelease":17,
                 "include":["sample.**"],"keep":["sample.Kept"],"preserveLineNumbers":true,
                 "rename":{"privateMethods":true,"privateFields":false}%s}
                """.formatted(shrink == null ? "" : ",\"shrink\":" + shrink));
    }

    private String execute(Path file) throws Exception {
        var proc = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xverify:all","-jar",file.toString()).redirectErrorStream(true).start();
        String result = new String(proc.getInputStream().readAllBytes(), UTF_8);
        assertEquals(0,proc.waitFor(),result);
        return result;
    }

    @Test void executableWithApacheCommonsCsv() throws Exception {
        var input = fixture(true);
        var expected = execute(input);
        assertEquals("42PluginService65b",expected);
        var original = Files.readAllBytes(input);
        var config = config("""
                ["sample.A","sample.B","sample.Worker.left()V","sample.Worker.right()V"]
                """);
        new BuildCommand().run(config,System.out);
        var output = dir.resolve("out/app-obf.jar");
        assertEquals(expected,execute(output));
        assertArrayEquals(original,Files.readAllBytes(input));
        try (var jar = new JarFile(output.toFile())) {
            assertNull(jar.getEntry("sample/A.class"));
            assertNull(jar.getEntry("sample/B.class"));
            assertNotNull(jar.getEntry("sample/Kept.class"));
            try (var in = jar.getInputStream(jar.getEntry("sample/Worker.class"))) {
                var members = nexo.bytecode.ClassSymbolReader.read(in).members();
                assertEquals(6,members.size()); // generic, constructor, run, live, byHandle, old
            }
        }
        var map = Files.readString(dir.resolve("out/mapping.json"));
        assertFalse(map.contains("left") || map.contains("right"));
        assertTrue(map.contains("old"));
        var report = JsonParser.parseString(Files.readString(dir.resolve("out/report.json"))).getAsJsonObject();
        assertEquals(4,report.getAsJsonArray("removed").size());
        assertEquals(Files.size(output),report.get("outputBytes").getAsLong());
    }

    @Test void rejectsProtectedUnknownAndPartialCyclesBeforeWriting() throws Exception {
        fixture(false);
        for (String target : new String[]{"sample.App","sample.Plugin","sample.Kept","sample.App$Service",
                "sample.Worker.live()I","sample.Worker.byHandle()I","sample.GenericOnly","sample.Worker.run()I","sample.A","sample.Worker.left()V","data","missing"}) {
            var file = config("[\"" + target + "\"]");
            var ex = assertThrows(IOException.class, () -> new BuildCommand().run(file,System.out),target);
            assertTrue(ex.getMessage().contains("shrink"), ex.toString());
            assertFalse(Files.exists(dir.resolve("out")));
        }
    }

    @Test void defaultsAndMalformedOptions() throws Exception {
        fixture(false);
        for (String bad : new String[]{"true","null","[\"\"]","[\"sample.A\",\"sample.A\"]"}) {
            var file = config(bad);
            assertThrows(ConfigException.class, () -> ConfigParser.parseFile(file));
        }
        new BuildCommand().run(config(null),System.out);
        try (var jar = new JarFile(dir.resolve("out/app-obf.jar").toFile())) {
            assertNotNull(jar.getEntry("sample/A.class"));
        }
        assertTrue(Files.readString(dir.resolve("out/mapping.json")).contains("left"));
    }
}
