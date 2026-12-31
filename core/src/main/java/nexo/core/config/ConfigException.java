package nexo.core.config;

/**
 * Error de configuración accionable: siempre dice qué campo, qué se esperaba
 * y qué se encontró — nunca una excepción genérica (ver ROADMAP.md, Hito 1,
 * criterio "Configuración").
 */
public final class ConfigException extends RuntimeException {
    public ConfigException(String message) {
        super(message);
    }
}
