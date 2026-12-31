package nexo.cli;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.tools.ToolProvider;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.jar.*;
import static org.junit.jupiter.api.Assertions.*;

class UnusedTest {
    @TempDir Path dir;

    private Path fixture(boolean main, String lookup, boolean omitDependency) throws Exception {
        var src = Files.writeString(dir.resolve("App.java"), """
                package demo;
                public class App {
                    public static void main(String[] args) throws Exception {
                        Worker.start();
                        Class.forName(%s);
                    }
                }
                class Worker {
                    static void start() { called(); }
                    private static void called() { new Leaf(); }
                    private static void unused() {}
                }
                class Leaf {}
                class Left { Right other; }
                class Right { Left other; }
                class Reflected { private void callback() {} }
                class Kept { private void callback() {} }
                class Plugin implements Api {}
                interface Api {}
                @Deprecated class Annotated {}
                """.formatted(lookup));
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "17", "-d", dir.toString(), src.toString()));
        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        if (main) manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "demo.App");
        try (var jar = new JarOutputStream(Files.newOutputStream(dir.resolve("app.jar")), manifest);
             var files = Files.list(dir.resolve("demo"))) {
            for (var path : files.toList()) {
                if (omitDependency && path.endsWith("Leaf.class")) continue;
                jar.putNextEntry(new JarEntry("demo/" + path.getFileName()));
                Files.copy(path, jar);
            }
            jar.putNextEntry(new JarEntry("META-INF/services/demo.Api"));
            jar.write(" demo.Plugin # provider".getBytes(StandardCharsets.UTF_8));
            jar.putNextEntry(new JarEntry("config.properties"));
        }
        return Files.writeString(dir.resolve("config.json"), """
                {"schemaVersion":1,"input":"app.jar","outputDir":"out","targetRelease":21,
                 "include":["demo.**"],"keep":["demo.Kept"],"preserveLineNumbers":true,
                 "rename":{"privateMethods":false,"privateFields":false}}
                """);
    }

    private String run(Path config) {
        var out = new ByteArrayOutputStream();
        int status = Main.run(new String[]{"unused","--config",config.toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8), System.err);
        assertEquals(0, status);
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test void reportsOnlyIsolatedCycleAndUnusedPrivateMethod() throws Exception {
        var config = fixture(true, "\"demo.Reflected\"", false);
        var jar = dir.resolve("app.jar");
        var original = Files.readAllBytes(jar);
        var json = run(config);
        assertEquals(json, run(config));
        assertArrayEquals(original, Files.readAllBytes(jar));
        assertFalse(Files.exists(dir.resolve("out")));
        JsonObject report = JsonParser.parseString(json).getAsJsonObject();
        assertTrue(report.getAsJsonArray("warnings").isEmpty(), json);
        assertEquals(2, report.get("classCandidates").getAsInt(), json);
        assertEquals(1, report.get("methodCandidates").getAsInt(), json);
        var items = report.getAsJsonArray("candidates");
        assertEquals("demo.Left", items.get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("demo.Right", items.get(1).getAsJsonObject().get("name").getAsString());
        assertEquals("demo.Worker.unused()V", items.get(2).getAsJsonObject().get("name").getAsString());
        var resources = report.getAsJsonArray("resources");
        assertEquals("KEEP", resources.get(0).getAsJsonObject().get("kind").getAsString());
        assertEquals("REVIEW", resources.get(1).getAsJsonObject().get("kind").getAsString());
    }

    private void suspended(Path config, String reason) {
        var report = JsonParser.parseString(run(config)).getAsJsonObject();
        assertTrue(report.getAsJsonArray("warnings").toString().contains(reason), report.toString());
        assertTrue(report.getAsJsonArray("candidates").isEmpty());
    }

    @Test void library() throws Exception {
        suspended(fixture(false, "\"demo.Reflected\"", false), "Main-Class");
    }
    @Test void dynamicName() throws Exception {
        suspended(fixture(true, "args[0]", false), "dinámica");
    }
    @Test void unresolved() throws Exception {
        suspended(fixture(true, "\"demo.Reflected\"", true), "demo.Leaf");
    }
}
