package nexo.core.config;

import java.nio.file.Path;
import java.util.List;

/**
 * nexo.json ya validado. targetRelease es obligatorio y sin default implícito
 * (ver ARCHITECTURE.md, sección 2 — es la corrección más urgente de la revisión
 * técnica): sin él, la resolución de referencias no puede distinguir la
 * superficie de API del programa de entrada de la del JDK que ejecuta Nexo.
 */
public record NexoConfig(
        long schemaVersion,
        Path input,
        Path outputDir,
        List<Path> classpath,
        int targetRelease,
        List<String> include,
        List<String> keep,
        RenameConfig rename,
        boolean preserveLineNumbers,
        Path configDir,
        List<String> shrink) {

    public NexoConfig {
        shrink = List.copyOf(shrink);
    }

    public NexoConfig(long schemaVersion, Path input, Path outputDir, List<Path> classpath,
                      int targetRelease, List<String> include, List<String> keep,
                      RenameConfig rename, boolean preserveLineNumbers, Path configDir) {
        this(schemaVersion, input, outputDir, classpath, targetRelease, include, keep,
                rename, preserveLineNumbers, configDir, List.of());
    }

    public record RenameConfig(boolean privateMethods, boolean privateFields, String alphabet,
                               boolean locals, boolean integerExpressions) {
        public RenameConfig(boolean methods, boolean fields) {
            this(methods, fields, "latin", false, false);
        }
    }

    /** Resuelve una ruta de la config contra el directorio del archivo de configuración. */
    public Path resolve(Path relativeOrAbsolute) {
        return configDir.resolve(relativeOrAbsolute).normalize();
    }
}
