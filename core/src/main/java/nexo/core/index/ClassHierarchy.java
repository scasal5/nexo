package nexo.core.index;

import nexo.bytecode.ClassSymbols;
import nexo.bytecode.MemberSymbol;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Resuelve la cadena de herencia de una clase contra el {@link GlobalIndex}
 * completo (JAR de entrada + classpath), tal como exige ARCHITECTURE.md
 * sección 3: la detección de colisiones de nombre no puede mirar solo la
 * propia clase.
 *
 * <p>Simplificación declarada para Hito 1: se consideran "visibles" todos los
 * miembros no privados de la cadena de ancestros, sin distinguir
 * package-private por paquete distinto (eso exigiría resolver el paquete real
 * de cada ancestro con la misma fidelidad que el JDK, fuera de alcance acá).
 * Es una simplificación conservadora: puede marcar como colisión algo que en
 * realidad no lo es, nunca al revés.
 */
public final class ClassHierarchy {

    private final GlobalIndex index;

    public ClassHierarchy(GlobalIndex index) {
        this.index = index;
    }

    public record Resolution(List<String> ancestorChain, Set<String> unresolvedAncestors) {
    }

    public Resolution resolveAncestors(String internalName) {
        List<String> chain = new ArrayList<>();
        Set<String> unresolved = new LinkedHashSet<>();
        Set<String> visited = new LinkedHashSet<>();

        var pending = new java.util.ArrayDeque<String>();
        pending.add(internalName);
        while (!pending.isEmpty()) {
            String current = pending.remove();
            if (!visited.add(current)) continue;
            var cls = index.find(current);
            if (cls.isEmpty()) {
                unresolved.add(current);
                continue;
            }
            if (!current.equals(internalName)) chain.add(current);
            if (cls.get().superName() != null) pending.add(cls.get().superName());
            pending.addAll(cls.get().interfaces());
        }
        return new Resolution(List.copyOf(chain), unresolved);
    }

    /**
     * Nombres de miembros no privados visibles desde {@code internalName} a
     * través de toda su cadena de herencia (ver simplificación en la doc de
     * la clase). No incluye los miembros declarados en la propia clase.
     */
    public Set<String> visibleInheritedMemberNames(String internalName) {
        Set<String> visible = new LinkedHashSet<>();
        Resolution resolution = resolveAncestors(internalName);
        for (String ancestor : resolution.ancestorChain()) {
            index.find(ancestor).ifPresent(symbols -> {
                for (MemberSymbol member : symbols.members()) {
                    if (!member.isPrivate()) {
                        visible.add(member.name());
                    }
                }
            });
        }
        return visible;
    }
}
