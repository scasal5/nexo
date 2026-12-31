package nexo.bytecode;

/**
 * Un miembro (método o campo) tal como aparece en el bytecode: por nombre y
 * descriptor JVM, no por firma de código fuente (ver README, "Resolver":
 * "identificar cada miembro por clase propietaria, nombre y descriptor JVM").
 */
public record MemberSymbol(
        MemberKind kind,
        String name,
        String descriptor,
        int access,
        boolean isSynthetic,
        boolean isBridge) {

    public boolean isPrivate() {
        return (access & java.lang.reflect.Modifier.PRIVATE) != 0;
    }

    public boolean isStatic() {
        return (access & java.lang.reflect.Modifier.STATIC) != 0;
    }

    public boolean isTransient() {
        return kind == MemberKind.FIELD && (access & java.lang.reflect.Modifier.TRANSIENT) != 0;
    }

    /** Clave estable para detectar colisiones: incluye descriptor, no solo nombre. */
    public String key() {
        return name + descriptor;
    }
}
