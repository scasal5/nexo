package nexo.cli;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.*;
import java.nio.file.*;
import java.util.jar.*;

import static org.junit.jupiter.api.Assertions.*;

class BuildTest {
    @TempDir Path dir;

    private Path fixture(boolean signed) throws Exception {
        Path src = dir.resolve("Sample.java");
        Files.writeString(src, """
            import java.io.*;
            import java.util.function.Supplier;
            public class Sample {
                static class Data implements Serializable {
                    private String text = "ok";
                    private Object readResolve() { return this; }
                }
                static class Worker {
                    private int number = 42;
                    private Worker() {}
                    private int get() { return number; }
                    private String suffix() { return "!"; }
                }
                public static void main(String[] args) throws Exception {
                    Worker w = new Worker();
                    var buffer = new ByteArrayOutputStream();
                    Supplier<String> fn = (Supplier<String> & Serializable) w::suffix;
                    try (var out = new ObjectOutputStream(buffer)) {
                        out.writeObject(new Data());
                    }
                    var in = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()));
                    System.out.print(((Data)in.readObject()).text + w.get() + fn.get());
                }
            }
            """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "17", "-d", dir.toString(), src.toString()));
        Path jar = dir.resolve("demo.jar");
        try (var out = new JarOutputStream(Files.newOutputStream(jar));
             var files = Files.newDirectoryStream(dir, "*.class")) {
            for (Path file : files) {
                out.putNextEntry(new JarEntry(file.getFileName().toString()));
                Files.copy(file, out);
            }
            out.putNextEntry(new JarEntry(signed ? "META-INF/TEST.SF" : "data.txt"));
            out.write(42);
        }
        Path config = dir.resolve("nexo.json");
        Files.writeString(config, """
            {"schemaVersion":1,"input":"demo.jar","outputDir":"out","targetRelease":17,
             "include":["Sample$Worker","Sample$Data"],"keep":["Sample"],
             "rename":{"privateMethods":true,"privateFields":true},"preserveLineNumbers":true}
            """);
        return config;
    }

    @Test void nestmatesAndSerialization() throws Exception {
        var config = fixture(false);
        new BuildCommand().run(config, System.out);
        var jar = dir.resolve("out/demo-obf.jar");
        var map = JsonParser.parseString(Files.readString(dir.resolve("out/mapping.json"))).getAsJsonObject();
        var entries = map.getAsJsonArray("entries");
        assertTrue(entries.asList().stream().anyMatch(e -> e.getAsJsonObject().get("name").getAsString().equals("number")));
        assertFalse(entries.asList().stream().anyMatch(e -> e.getAsJsonObject().get("name").getAsString().equals("text")));
        try (var file = new JarFile(jar.toFile())) {
            assertEquals(42, file.getInputStream(file.getJarEntry("data.txt")).read());
            assertNull(file.getEntry("mapping.json"));
        }
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xverify:all", "-cp", jar.toString(), "Sample").redirectErrorStream(true).start();
        String text = new String(process.getInputStream().readAllBytes());
        assertEquals(0, process.waitFor(), text);
        assertTrue(text.endsWith("ok42!"), text);
        var original = Files.readAllBytes(jar);
        assertThrows(IOException.class, () -> new BuildCommand().run(config, System.out));
        assertArrayEquals(original, Files.readAllBytes(jar));
    }

    @Test void signedArchiveLeavesNoOutput() throws Exception {
        var config = fixture(true);
        assertThrows(IOException.class, () -> new BuildCommand().run(config, System.out));
        assertFalse(Files.exists(dir.resolve("out")));
        try (var files = Files.list(dir)) {
            assertFalse(files.anyMatch(p -> p.getFileName().toString().startsWith(".nexo-")));
        }
    }
}
