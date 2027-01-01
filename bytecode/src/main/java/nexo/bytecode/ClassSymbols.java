package nexo.bytecode;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Todo lo que Nexo necesita saber de una clase para el índice global, leído
 * una sola vez del bytecode: identidad, jerarquía, miembros y las clases que
 * referencia (para "detectar dependencias faltantes", ver README).
 *
 * @param internalName      nombre interno JVM (con '/'), ej. "com/demo/core/Precios"
 * @param superName         nombre interno de la superclase, o null para java/lang/Object en sí mismo
 * @param interfaces        interfaces implementadas, nombres internos
 * @param classFileMajorVersion versión mayor del class file (Java 17 = 61, Java 21 = 65)
 * @param members           métodos y campos declarados directamente en esta clase
 * @param referencedClasses nombres internos de clases referenciadas desde el bytecode
 *                           (superclase/interfaces incluidas) — candidatos a "dependencia"
 */
public record ClassSymbols(
        String internalName,
        String superName,
        List<String> interfaces,
        int classFileMajorVersion,
        List<MemberSymbol> members,
        Set<String> referencedClasses,
        Set<Reference> references,
        UsageHints hints) {
    public record UsageHints(boolean publicType, boolean annotated, boolean dynamicLookup, Set<String> literals,
                             Map<Reference, Set<Reference>> calls) {}

    public ClassSymbols(String name, String parent, List<String> interfaces, int major,
                        List<MemberSymbol> members, Set<String> classes, Set<Reference> references) {
        this(name, parent, interfaces, major, members, classes, references,
                new UsageHints(false, false, false, Set.of(), Map.of()));
    }

    public record Reference(String owner, String name, String descriptor) implements Comparable<Reference> {
        @Override public int compareTo(Reference other) {
            return java.util.Comparator.comparing(Reference::owner).thenComparing(Reference::name)
                    .thenComparing(Reference::descriptor).compare(this, other);
        }
    }

    public ClassSymbols(String name, String parent, List<String> interfaces, int major,
                        List<MemberSymbol> members, Set<String> classes) {
        this(name, parent, interfaces, major, members, classes, Set.of());
    }
}
