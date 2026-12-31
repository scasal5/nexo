package nexo.core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigParserTest {

    @Test
    void parseaConfiguracionValida(@TempDir Path dir) throws IOException {
        Path input = dir.resolve("demo.jar");
        Files.writeString(input, "contenido no relevante para este test");

        String json = """
                {
                  "schemaVersion": 1,
                  "input": "demo.jar",
                  "outputDir": "build/nexo",
                  "classpath": [],
                  "targetRelease": 21,
                  "include": ["com.demo.**"],
                  "keep": ["com.demo.api.**", "com.demo.Main"],
                  "rename": { "privateMethods": true, "privateFields": false },
                  "preserveLineNumbers": true
                }
                """;

        NexoConfig config = ConfigParser.parse(json, dir);

        assertEquals(21, config.targetRelease());
        assertEquals(input, config.input());
        assertTrue(config.rename().privateMethods());
        assertTrue(config.include().contains("com.demo.**"));
    }

    @Test
    void fallaConMensajeClaroSiFaltaTargetRelease(@TempDir Path dir) throws IOException {
        Path input = dir.resolve("demo.jar");
        Files.writeString(input, "x");

        String json = """
                {
                  "schemaVersion": 1,
                  "input": "demo.jar",
                  "outputDir": "build/nexo",
                  "include": [],
                  "keep": [],
                  "rename": { "privateMethods": false, "privateFields": false },
                  "preserveLineNumbers": true
                }
                """;

        ConfigException ex = assertThrows(ConfigException.class, () -> ConfigParser.parse(json, dir));
        assertTrue(ex.getMessage().contains("targetRelease"), "el error debe mencionar el campo que falta");
    }

    @Test
    void fallaConMensajeClaroSiHayClaveDesconocida(@TempDir Path dir) throws IOException {
        Path input = dir.resolve("demo.jar");
        Files.writeString(input, "x");

        String json = """
                {
                  "schemaVersion": 1,
                  "input": "demo.jar",
                  "outputDir": "build/nexo",
                  "targetRelease": 21,
                  "include": [],
                  "keep": [],
                  "rename": { "privateMethods": false, "privateFields": false },
                  "preserveLineNumbers": true,
                  "unaClaveQueNoExiste": true
                }
                """;

        ConfigException ex = assertThrows(ConfigException.class, () -> ConfigParser.parse(json, dir));
        assertTrue(ex.getMessage().contains("unaClaveQueNoExiste"));
    }

    @Test
    void fallaSiInputNoExiste(@TempDir Path dir) {
        String json = """
                {
                  "schemaVersion": 1,
                  "input": "no-existe.jar",
                  "outputDir": "build/nexo",
                  "targetRelease": 21,
                  "include": [],
                  "keep": [],
                  "rename": { "privateMethods": false, "privateFields": false },
                  "preserveLineNumbers": true
                }
                """;

        assertThrows(ConfigException.class, () -> ConfigParser.parse(json, dir));
    }
}
