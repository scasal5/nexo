package nexo.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lector JSON interno, acotado a lo que {@code nexo.json} necesita: objetos,
 * arreglos, strings (con escapes estándar), números y booleanos. No es un
 * parser JSON de propósito general — decisión documentada en
 * core/build.gradle.kts. Si el schema de configuración crece más allá de un
 * documento plano, esto se reemplaza por una librería real.
 *
 * <p>Produce árboles de {@code Map<String,Object>}, {@code List<Object>},
 * {@code String}, {@code Long}, {@code Boolean} y {@code null}.
 */
final class MinimalJsonParser {

    private final String source;
    private int pos;

    private MinimalJsonParser(String source) {
        this.source = source;
    }

    static Object parse(String source) {
        MinimalJsonParser parser = new MinimalJsonParser(source);
        parser.skipWhitespace();
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (parser.pos != parser.source.length()) {
            throw parser.error("contenido inesperado después del valor raíz");
        }
        return value;
    }

    private Object parseValue() {
        if (pos >= source.length()) {
            throw error("se esperaba un valor y se llegó al final del archivo");
        }
        char c = source.charAt(pos);
        return switch (c) {
            case '{' -> parseObject();
            case '[' -> parseArray();
            case '"' -> parseString();
            case 't', 'f' -> parseBoolean();
            case 'n' -> parseNull();
            default -> parseNumber();
        };
    }

    private Map<String, Object> parseObject() {
        Map<String, Object> result = new LinkedHashMap<>();
        expect('{');
        skipWhitespace();
        if (peek() == '}') {
            pos++;
            return result;
        }
        while (true) {
            skipWhitespace();
            if (peek() != '"') {
                throw error("se esperaba una clave entre comillas");
            }
            String key = parseString();
            skipWhitespace();
            expect(':');
            skipWhitespace();
            Object value = parseValue();
            result.put(key, value);
            skipWhitespace();
            char next = peek();
            if (next == ',') {
                pos++;
                continue;
            }
            if (next == '}') {
                pos++;
                return result;
            }
            throw error("se esperaba ',' o '}' dentro de un objeto");
        }
    }

    private List<Object> parseArray() {
        List<Object> result = new ArrayList<>();
        expect('[');
        skipWhitespace();
        if (peek() == ']') {
            pos++;
            return result;
        }
        while (true) {
            skipWhitespace();
            result.add(parseValue());
            skipWhitespace();
            char next = peek();
            if (next == ',') {
                pos++;
                continue;
            }
            if (next == ']') {
                pos++;
                return result;
            }
            throw error("se esperaba ',' o ']' dentro de un arreglo");
        }
    }

    private String parseString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= source.length()) {
                throw error("string sin cerrar");
            }
            char c = source.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= source.length()) {
                    throw error("escape incompleto al final del string");
                }
                char esc = source.charAt(pos++);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        if (pos + 4 > source.length()) {
                            throw error("escape unicode incompleto");
                        }
                        String hex = source.substring(pos, pos + 4);
                        sb.append((char) Integer.parseInt(hex, 16));
                        pos += 4;
                    }
                    default -> throw error("escape desconocido: \\" + esc);
                }
            } else {
                sb.append(c);
            }
        }
    }

    private Boolean parseBoolean() {
        if (source.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        }
        if (source.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        }
        throw error("valor booleano inválido");
    }

    private Object parseNull() {
        if (source.startsWith("null", pos)) {
            pos += 4;
            return null;
        }
        throw error("valor inválido, se esperaba 'null'");
    }

    private Long parseNumber() {
        int start = pos;
        if (peek() == '-') {
            pos++;
        }
        if (!hasDigit()) {
            throw error("se esperaba un dígito ASCII (0-9)");
        }
        boolean startsWithZero = source.charAt(pos) == '0';
        pos++;
        if (startsWithZero && hasDigit()) {
            throw error("no se permiten ceros iniciales");
        }
        while (hasDigit()) {
            pos++;
        }
        if (pos < source.length() && (source.charAt(pos) == '.' || source.charAt(pos) == 'e'
                || source.charAt(pos) == 'E')) {
            throw error("nexo.json no admite números con decimales o exponentes en este campo");
        }
        try {
            return Long.parseLong(source, start, pos, 10);
        } catch (NumberFormatException overflow) {
            pos = start;
            throw error("entero fuera del rango de 64 bits");
        }
    }

    private boolean hasDigit() {
        return pos < source.length() && source.charAt(pos) >= '0' && source.charAt(pos) <= '9';
    }

    private void expect(char c) {
        if (pos >= source.length() || source.charAt(pos) != c) {
            throw error("se esperaba '" + c + "'");
        }
        pos++;
    }

    private char peek() {
        if (pos >= source.length()) {
            throw error("fin de archivo inesperado");
        }
        return source.charAt(pos);
    }

    private void skipWhitespace() {
        while (pos < source.length() && Character.isWhitespace(source.charAt(pos))) {
            pos++;
        }
    }

    private ConfigException error(String message) {
        int line = 1;
        int col = 1;
        for (int i = 0; i < pos && i < source.length(); i++) {
            if (source.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        return new ConfigException("Error de sintaxis JSON en línea " + line + ", columna " + col + ": " + message);
    }
}
