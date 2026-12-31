package nexo.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.tools.ToolProvider;

import java.io.*;
import java.nio.file.*;
import java.util.jar.*;

import static org.junit.jupiter.api.Assertions.*;

class CompactTest {
    @TempDir Path dir;

    @Test void unicodePreviewAndExecution() throws Exception {
        var src = Files.writeString(dir.resolve("Price.java"), """
            public class Price {
                private static int discount(int precio) {
                    int total = precio / 10;
                    return precio - total;
                }
                public static void main(String[] args) {
                    System.out.print(discount(1000));
                    System.out.print("  x  y  ");
                    System.out.print(Integer.MIN_VALUE);
                    System.out.print(Integer.MAX_VALUE);
                }
            }
            """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-parameters", "-g", "-d", dir.toString(), src.toString()));
        try (var jar = new JarOutputStream(Files.newOutputStream(dir.resolve("price.jar")))) {
            jar.putNextEntry(new JarEntry("Price.class"));
            Files.copy(dir.resolve("Price.class"), jar);
        }
        for (String alphabet : new String[]{"chinese", "arabic"}) {
            var config = Files.writeString(dir.resolve("config.json"), """
                {"schemaVersion":1,"input":"price.jar","outputDir":"%s","targetRelease":21,
                "include":["Price"],"keep":[],"preserveLineNumbers":true,
                "rename":{"privateMethods":true,"privateFields":false,"locals":true,
                "integerExpressions":true,"alphabet":"%s"}}
                """.formatted(alphabet, alphabet));
            new BuildCommand().run(config, System.out);
            var jar = dir.resolve(alphabet).resolve("price-obf.jar");
            var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Xverify:all", "-cp", jar.toString(), "Price").redirectErrorStream(true).start();
            var result = new String(process.getInputStream().readAllBytes());
            assertEquals(0, process.waitFor(), result);
            assertEquals("900  x  y  -21474836482147483647", result);
            var bytes = new ByteArrayOutputStream();
            var name = alphabet.equals("chinese") ? "甲" : "ا";
            assertEquals(0, Main.run(new String[]{"preview","--jar",jar.toString(),"--class","Price"},
                    new PrintStream(bytes, true, java.nio.charset.StandardCharsets.UTF_8), System.err));
            String line = bytes.toString(java.nio.charset.StandardCharsets.UTF_8).strip();
            System.out.println(line);
            assertEquals(1, line.lines().count());
            assertTrue(line.contains(name), line);
            assertFalse(line.contains("precio") || line.contains("total") || line.contains("discount"), line);
            assertTrue(line.contains("  x  y  "), line);
            try (var file = new JarFile(jar.toFile())) {
                var raw = new String(file.getInputStream(file.getEntry("Price.class")).readAllBytes(),
                        java.nio.charset.StandardCharsets.ISO_8859_1);
                assertFalse(raw.contains("precio") || raw.contains("total"));
            }
        }
    }
}
