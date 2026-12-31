package nexo.core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JsonNumberTest {
    @ParameterizedTest
    @CsvSource({
        "-, 19, dígito ASCII",
        "١, 18, dígito ASCII",
        "１, 18, dígito ASCII",
        "01, 19, ceros iniciales",
        "-01, 20, ceros iniciales",
        "9223372036854775808, 18, fuera del rango",
        "-9223372036854775809, 18, fuera del rango"
    })
    void rejectsBadNumberWithLocation(String token, int column, String reason) {
        String json = "{\n\"schemaVersion\": " + token + "}";
        var ex = assertThrows(ConfigException.class, () -> ConfigParser.parse(json, Path.of(".")));
        assertTrue(ex.getMessage().contains("línea 2, columna " + column + ":"), ex::getMessage);
        assertTrue(ex.getMessage().contains(reason), ex::getMessage);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0", "1", "-1", "17", "21", "-9223372036854775808", "9223372036854775807"})
    void acceptsIntegerLimits(String token) {
        assertEquals(Long.valueOf(token), MinimalJsonParser.parse(token));
    }

    @Test void largeReleaseIsAConfigError() {
        String json = """
                {"schemaVersion":1,"input":"a.jar","outputDir":"out","targetRelease":4294967313}
                """;
        var ex = assertThrows(ConfigException.class, () -> ConfigParser.parse(json, Path.of(".")));
        assertTrue(ex.getMessage().contains("targetRelease no soportado: 4294967313"));
    }
}
