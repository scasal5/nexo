package nexo.cli;

import com.google.gson.Gson;
import nexo.cli.Mapping.Change;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.jar.*;
import javax.tools.ToolProvider;

import static org.junit.jupiter.api.Assertions.*;

class RetraceTest {
    @TempDir Path dir;

    @Test void preservesUnknownFramesMessagesAndLineEndings() {
        var entries = List.of(new Change("p.A$B", "one", "()V", "a"),
                new Change("p.A$B", "two", "(I)V", "b"),
                new Change("p.A$B", "field", "I", "c"));
        String trace = "Caused by: p.A$B.a(message)\r\n\tat loader/mod@1/p.A$B.a(A.java:3)\r\n"
                + "Suppressed: test\n  at p.A$B.b(Unknown Source)\n  at p.A$B.c(Native Method)\n"
                + "  at p.Other.a(Other.java:4)\n  ... 2 more";
        assertEquals(trace.replace(".a(A.java", ".one(A.java").replace(".b(Unknown", ".two(Unknown"),
                RetraceCommand.restore(trace, entries));
    }

    @Test void ambiguousFramesListCandidatesInsteadOfGuessing() {
        var entries = List.of(new Change("Price", "discount", "(I)I", "a"),
                new Change("Price", "discount", "(D)D", "a"));
        assertEquals("at Price.a(Unknown Source) [ambiguo: discount(D)D, discount(I)I]",
                RetraceCommand.restore("at Price.a(Unknown Source)", entries));
    }

    @Test void rejectsBadInputBeforePrinting() throws Exception {
        var trace = Files.writeString(dir.resolve("trace"), "at Price.a(Unknown Source)");
        var map = dir.resolve("mapping.json");
        var jar = Files.writeString(dir.resolve("unrelated.jar"), "wrong");
        var args = new String[]{"retrace", "--mapping", map.toString(), "--trace", trace.toString(),
                "--jar", jar.toString()};
        var output = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        for (String invalid : List.of("{}", "{bad", "null", new Gson().toJson(
                new Mapping(1, 21, "0".repeat(64), "1".repeat(64), List.of())))) {
            Files.writeString(map, invalid);
            assertEquals(1, Main.run(args, new PrintStream(output), new PrintStream(err)));
        }
        assertTrue(err.toString().contains("SHA-256"));
        assertEquals(0, output.size());
        assertEquals(1, Main.run(new String[]{"retrace"}, System.out, System.err));
    }

    @Test void withLines() throws Exception { roundTrip("-g"); }
    @Test void withoutDebugMetadata() throws Exception { roundTrip("-g:none"); }

    private void roundTrip(String debug) throws Exception {
        var source = Files.writeString(dir.resolve("Price.java"), """
                public class Price {
                    public static void main(String[] args) { discount(1); }
                    private static void discount(int value) { discount("test"); }
                    private static void discount(String value) { throw new IllegalArgumentException(value); }
                }
                """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                debug, "-d", dir.toString(), source.toString()));
        Path input = dir.resolve("price.jar");
        try (var out = new JarOutputStream(Files.newOutputStream(input))) {
            out.putNextEntry(new JarEntry("Price.class"));
            Files.copy(dir.resolve("Price.class"), out);
        }
        var config = Files.writeString(dir.resolve("config.json"), """
            {"schemaVersion":1,"input":"price.jar","outputDir":"out","targetRelease":21,
             "include":["Price"],"keep":[],"rename":{"privateMethods":true,"privateFields":false},
             "preserveLineNumbers":true}
            """);
        new BuildCommand().run(config, System.out);
        var jar = dir.resolve("out/price-obf.jar");
        var expected = failDemo(input);
        var raw = failDemo(jar);
        assertNotEquals(expected, raw);
        assertFalse(raw.contains("Price.discount("));
        assertTrue(expected.contains(debug.equals("-g") ? "Price.java:4" : "Unknown Source"));
        var trace = Files.writeString(dir.resolve("trace.txt"), raw);
        var output = new ByteArrayOutputStream();
        assertEquals(0, Main.run(new String[]{"retrace", "--trace", trace.toString(),
                "--mapping", dir.resolve("out/mapping.json").toString(), "--jar", jar.toString()},
                new PrintStream(output), System.err));
        assertEquals(expected, output.toString());
    }

    private String failDemo(Path jar) throws Exception {
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xverify:all", "-cp", jar.toString(), "Price").redirectErrorStream(true).start();
        var trace = new String(process.getInputStream().readAllBytes());
        assertEquals(1, process.waitFor(), trace);
        return trace;
    }
}
