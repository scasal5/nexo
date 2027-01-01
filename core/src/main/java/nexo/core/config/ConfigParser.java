package nexo.core.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Valida nexo.json contra el schema de 0.1 (ver README_v2.md, "Configuración
 * de ejemplo" y "Alcance de la versión 0.1"). Solo las claves documentadas
 * son válidas — una clave desconocida es un error, no se ignora en silencio.
 */
public final class ConfigParser {

    private static final Set<String> KNOWN_KEYS = Set.of(
            "schemaVersion", "input", "outputDir", "classpath", "targetRelease",
            "include", "keep", "rename", "preserveLineNumbers", "shrink");

    private static final Set<Integer> SUPPORTED_RELEASES = Set.of(17, 21);

    private ConfigParser() {
    }

    public static NexoConfig parseFile(Path configFile) {
        String content;
        try {
            content = Files.readString(configFile);
        } catch (IOException e) {
            throw new ConfigException("No se pudo leer el archivo de configuración '" + configFile + "': "
                    + e.getMessage());
        }
        Path configDir = configFile.toAbsolutePath().normalize().getParent();
        return parse(content, configDir);
    }

    @SuppressWarnings("unchecked")
    public static NexoConfig parse(String json, Path configDir) {
        Object root;
        try {
            root = MinimalJsonParser.parse(json);
        } catch (ConfigException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ConfigException("No se pudo interpretar nexo.json: " + e.getMessage());
        }

        if (!(root instanceof Map)) {
            throw new ConfigException("nexo.json debe tener un objeto JSON en la raíz");
        }
        Map<String, Object> map = (Map<String, Object>) root;

        for (String key : map.keySet()) {
            if (!KNOWN_KEYS.contains(key)) {
                throw new ConfigException("Clave desconocida en nexo.json: '" + key + "'. Claves válidas: "
                        + KNOWN_KEYS);
            }
        }

        long schemaVersion = requireLong(map, "schemaVersion");
        if (schemaVersion != 1) {
            throw new ConfigException("schemaVersion no soportado: " + schemaVersion + " (esperado: 1)");
        }

        String inputStr = requireString(map, "input");
        String outputDirStr = requireString(map, "outputDir");

        List<Path> classpath = new ArrayList<>();
        for (String entry : requireStringList(map, "classpath", true)) {
            classpath.add(configDir.resolve(entry).normalize());
        }

        if (!map.containsKey("targetRelease")) {
            throw new ConfigException(
                    "Falta 'targetRelease' en nexo.json. Es obligatorio desde la corrección de ARCHITECTURE.md "
                            + "(sección 2): sin él, Nexo no puede distinguir la superficie de API del programa de "
                            + "entrada de la del JDK que lo ejecuta. Valores soportados: " + SUPPORTED_RELEASES);
        }
        long targetReleaseLong = requireLong(map, "targetRelease");
        if (SUPPORTED_RELEASES.stream().noneMatch(release -> release.longValue() == targetReleaseLong)) {
            throw new ConfigException("targetRelease no soportado: " + targetReleaseLong + ". Valores soportados: "
                    + SUPPORTED_RELEASES);
        }
        int targetRelease = Math.toIntExact(targetReleaseLong);

        List<String> include = requireStringList(map, "include", true);
        List<String> keep = requireStringList(map, "keep", true);

        Object renameRaw = map.get("rename");
        if (!(renameRaw instanceof Map)) {
            throw new ConfigException("'rename' es obligatorio y debe ser un objeto con 'privateMethods' y "
                    + "'privateFields' booleanos");
        }
        Map<String, Object> renameMap = (Map<String, Object>) renameRaw;
        for (String key : renameMap.keySet()) {
            if (!Set.of("privateMethods", "privateFields", "alphabet", "locals", "integerExpressions").contains(key)) {
                throw new ConfigException("Clave desconocida: rename." + key);
            }
        }
        boolean privateMethods = requireBoolean(renameMap, "privateMethods", "rename.privateMethods");
        boolean privateFields = requireBoolean(renameMap, "privateFields", "rename.privateFields");

        String alphabet = renameMap.containsKey("alphabet") ? requireString(renameMap, "alphabet") : "latin";
        if (!Set.of("latin", "arabic", "chinese").contains(alphabet)) {
            throw new ConfigException("rename.alphabet debe ser latin, arabic o chinese");
        }
        boolean locals = renameMap.containsKey("locals") && requireBoolean(renameMap, "locals", "rename.locals");
        boolean expressions = renameMap.containsKey("integerExpressions")
                && requireBoolean(renameMap, "integerExpressions", "rename.integerExpressions");

        boolean preserveLineNumbers = requireBoolean(map, "preserveLineNumbers", "preserveLineNumbers");

        Path input = configDir.resolve(inputStr).normalize();
        for (Path dep : classpath) {
            if (!Files.isRegularFile(dep)) throw new ConfigException("classpath inválido: " + dep);
        }
        if (!Files.isRegularFile(input)) {
            throw new ConfigException("'input' no existe: " + input);
        }

        List<String> shrink = map.containsKey("shrink") ? requireStringList(map, "shrink", false) : List.of();
        if (shrink.stream().anyMatch(String::isBlank) || shrink.stream().distinct().count() != shrink.size()) {
            throw new ConfigException("shrink contiene nombres vacíos o duplicados");
        }
        return new NexoConfig(
                schemaVersion,
                input,
                configDir.resolve(outputDirStr).normalize(),
                List.copyOf(classpath),
                targetRelease,
                List.copyOf(include),
                List.copyOf(keep),
                new NexoConfig.RenameConfig(privateMethods, privateFields, alphabet, locals, expressions),
                preserveLineNumbers,
                configDir, shrink);
    }

    private static long requireLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof Long l)) {
            throw new ConfigException("'" + key + "' debe ser un número entero, se encontró: " + describe(value));
        }
        return l;
    }

    private static String requireString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof String s) || s.isBlank()) {
            throw new ConfigException("'" + key + "' debe ser un string no vacío, se encontró: " + describe(value));
        }
        return s;
    }

    private static boolean requireBoolean(Map<String, Object> map, String key, String displayName) {
        Object value = map.get(key);
        if (!(value instanceof Boolean b)) {
            throw new ConfigException("'" + displayName + "' debe ser true o false, se encontró: " + describe(value));
        }
        return b;
    }

    @SuppressWarnings("unchecked")
    private static List<String> requireStringList(Map<String, Object> map, String key, boolean allowMissing) {
        Object value = map.get(key);
        if (value == null) {
            if (allowMissing) {
                return List.of();
            }
            throw new ConfigException("Falta '" + key + "' en nexo.json");
        }
        if (!(value instanceof List<?> list)) {
            throw new ConfigException("'" + key + "' debe ser un arreglo de strings, se encontró: " + describe(value));
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String s)) {
                throw new ConfigException("'" + key + "' debe contener solo strings, se encontró: " + describe(item));
            }
            result.add(s);
        }
        return result;
    }

    private static String describe(Object value) {
        if (value == null) {
            return "null";
        }
        return "'" + value + "' (" + value.getClass().getSimpleName() + ")";
    }
}
