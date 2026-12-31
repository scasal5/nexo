package nexo.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {

    @Test
    void sinArgumentosDevuelveErrorDeConfiguracion() {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int code = Main.run(new String[0], new PrintStream(out), new PrintStream(err));
        assertEquals(Main.EXIT_CONFIG_ERROR, code);
    }

    @Test
    void comandoDesconocidoDevuelveErrorDeConfiguracion() {
        var err = new ByteArrayOutputStream();
        int code = Main.run(new String[] {"demoler"}, new PrintStream(new ByteArrayOutputStream()),
                new PrintStream(err));
        assertEquals(Main.EXIT_CONFIG_ERROR, code);
        assertTrue(err.toString().contains("demoler"));
    }

    @Test
    void buildYRetraceDevuelvenNoImplementado() {
        for (String comando : new String[] {"build", "retrace"}) {
            var err = new ByteArrayOutputStream();
            int code = Main.run(new String[] {comando}, new PrintStream(new ByteArrayOutputStream()),
                    new PrintStream(err));
            assertEquals(Main.EXIT_NOT_IMPLEMENTED, code, comando + " no debería fingir estar implementado");
        }
    }

    @Test
    void configuracionInvalidaPorFaltaDeTargetReleaseDaErrorAccionable(@TempDir Path dir) throws IOException {
        Path input = dir.resolve("demo.jar");
        Files.writeString(input, "no hace falta que sea un jar real para este caso");

        Path configFile = dir.resolve("nexo.json");
        Files.writeString(configFile, """
                {
                  "schemaVersion": 1,
                  "input": "demo.jar",
                  "outputDir": "build/nexo",
                  "include": [],
                  "keep": [],
                  "rename": { "privateMethods": false, "privateFields": false },
                  "preserveLineNumbers": true
                }
                """);

        var err = new ByteArrayOutputStream();
        int code = Main.run(new String[] {"inspect", "--config", configFile.toString()},
                new PrintStream(new ByteArrayOutputStream()), new PrintStream(err));

        assertEquals(Main.EXIT_CONFIG_ERROR, code);
        assertTrue(err.toString().contains("targetRelease"));
    }

    @Test
    void inspectEsReproducibleEntreDosCorridas(@TempDir Path dir) throws IOException {
        Path jar = buildTinyDemoJar(dir);

        Path configFile = dir.resolve("nexo.json");
        Files.writeString(configFile, """
                {
                  "schemaVersion": 1,
                  "input": "%s",
                  "outputDir": "build/nexo",
                  "targetRelease": 21,
                  "include": ["demo.**"],
                  "keep": ["demo.Main"],
                  "rename": { "privateMethods": true, "privateFields": false },
                  "preserveLineNumbers": true
                }
                """.formatted(jar.getFileName()));

        byte[] primeraCorrida = runInspectAndCapture(configFile);
        byte[] segundaCorrida = runInspectAndCapture(configFile);

        assertArrayEquals(primeraCorrida, segundaCorrida,
                "dos ejecuciones de inspect sobre la misma entrada deben producir salida idéntica"
                        + " (ROADMAP.md, Hito 1, criterio 'Reproducibilidad de inspect')");
    }

    private static byte[] runInspectAndCapture(Path configFile) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int code = Main.run(new String[] {"inspect", "--config", configFile.toString()},
                new PrintStream(out), new PrintStream(err));
        assertEquals(Main.EXIT_OK, code, "inspect falló: " + err);
        return out.toByteArray();
    }

    /** Compila y empaqueta una clase mínima en tiempo de test, sin depender de :examples:demo. */
    private static Path buildTinyDemoJar(Path dir) throws IOException {
        Path sourceDir = Files.createDirectories(dir.resolve("src/demo"));
        Path sourceFile = sourceDir.resolve("Main.java");
        Files.writeString(sourceFile, """
                package demo;
                public class Main {
                    public static void main(String[] args) {
                        System.out.println(calcular(10));
                    }
                    private static int calcular(int x) {
                        return x * 2;
                    }
                    private static int calcular(int x, int y) {
                        return x + y;
                    }
                }
                """);

        Path classesDir = Files.createDirectories(dir.resolve("classes"));
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int result = compiler.run(null, null, null,
                "-d", classesDir.toString(), sourceFile.toString());
        if (result != 0) {
            throw new IllegalStateException("No se pudo compilar la fixture de test");
        }

        Path jar = dir.resolve("demo.jar");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "demo.Main");

        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            Path classFile = classesDir.resolve("demo/Main.class");
            jos.putNextEntry(new JarEntry("demo/Main.class"));
            jos.write(Files.readAllBytes(classFile));
            jos.closeEntry();
        }
        return jar;
    }
}
