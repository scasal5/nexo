package nexo.core.plan;

import nexo.bytecode.ClassSymbols;
import nexo.bytecode.MemberSymbol;
import nexo.core.config.NexoConfig;
import nexo.core.index.ClassHierarchy;
import nexo.core.index.GlobalIndex;
import nexo.core.rules.RuleSet;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Etapa "Planificar" (README): aplica exclusiones primero, genera el plan
 * inmutable. No escribe nada — eso es Hito 2 ("Transformar" / "Verificar y
 * entregar").
 */
public final class InspectionPlanner {

    private final GlobalIndex index;
    private final ClassHierarchy hierarchy;
    private final RuleSet rules;
    private final NexoConfig config;

    public InspectionPlanner(GlobalIndex index, RuleSet rules, NexoConfig config) {
        this.index = index;
        this.hierarchy = new ClassHierarchy(index);
        this.rules = rules;
        this.config = config;
    }

    public List<PlanEntry> plan(String mainClassDotted) {
        List<PlanEntry> entries = new ArrayList<>();

        // TreeMap: orden alfabético por nombre interno, determinista
        // (ver ARCHITECTURE.md, sección 7).
        for (var e : new TreeMap<>(index.classesFromInputJar()).entrySet()) {
            String internalName = e.getKey();
            ClassSymbols symbols = e.getValue();
            String dotted = internalName.replace('/', '.');

            diagnoseClassFileVersion(entries, dotted, symbols);
            diagnoseUnresolvedReferences(entries, dotted, symbols);

            if (dotted.equals(mainClassDotted)) {
                entries.add(PlanEntry.keep(dotted, "manifest · Main-Class"));
                continue;
            }

            RuleSet.Decision decision = rules.classify(dotted);
            if (decision.kind() == RuleSet.Kind.KEEP) {
                entries.add(PlanEntry.keep(dotted, "regla · " + decision.matchedRule()));
                continue;
            }
            if (decision.kind() == RuleSet.Kind.NONE) {
                continue; // no mencionada por ninguna regla: no se toca, no se lista
            }

            // decision.kind() == INCLUDE: candidata a renombrado de privados
            planRenamesForClass(entries, internalName, dotted, symbols);
        }

        return List.copyOf(entries);
    }

    private void planRenamesForClass(
            List<PlanEntry> entries, String internalName, String dotted, ClassSymbols symbols) {

        if (config.rename().privateFields()) {
            entries.add(PlanEntry.warning(dotted,
                    "rename.privateFields=true no está implementado en Hito 1 (solo inspección) — "
                            + "ningún campo privado se incluye en este plan"));
        }

        if (!config.rename().privateMethods()) {
            return;
        }

        Set<String> forbidden = new LinkedHashSet<>(hierarchy.visibleInheritedMemberNames(internalName));
        for (MemberSymbol member : symbols.members()) forbidden.add(member.name());

        NameAllocator allocator = new NameAllocator(forbidden);

        List<MemberSymbol> privateMethods = symbols.members().stream()
                .filter(m -> m.kind() == nexo.bytecode.MemberKind.METHOD)
                .filter(MemberSymbol::isPrivate)
                .sorted(java.util.Comparator.comparing(MemberSymbol::key)) // orden determinista
                .toList();

        for (MemberSymbol member : privateMethods) {
            String subject = dotted + "." + member.name() + member.descriptor();

            if (member.name().startsWith("<") || java.lang.reflect.Modifier.isNative(member.access())
                    || Set.of("writeObject", "readObject", "readObjectNoData", "writeReplace",
                              "readResolve", "$deserializeLambda$").contains(member.name())) {
                entries.add(PlanEntry.keep(subject, "contrato JVM o serialización"));
                continue;
            }
            if (member.isSynthetic()) {
                // Simplificación conservadora de Hito 1: TODO método sintético se excluye
                // del renombrado, no solo los de lambdas serializables (ver ARCHITECTURE.md,
                // sección 3) — identificar con precisión cuáles son de lambdas serializables
                // queda pendiente, marcado ❓ en ese documento.
                entries.add(PlanEntry.warning(subject,
                        "privado · excluido del renombrado (método sintético, posible lambda — "
                                + "ver ARCHITECTURE.md sección 3)"));
                continue;
            }

            String plannedName = allocator.next();
            entries.add(PlanEntry.rename(subject, "privado", plannedName));
        }
    }

    private void diagnoseClassFileVersion(List<PlanEntry> entries, String dotted, ClassSymbols symbols) {
        int expected = JdkClassFileVersions.expectedMajorFor(config.targetRelease());
        if (symbols.classFileMajorVersion() > expected) {
            entries.add(PlanEntry.warning(dotted,
                    "compilada con una versión de class file (" + symbols.classFileMajorVersion()
                            + ") más nueva que la esperada para targetRelease=" + config.targetRelease()
                            + " (" + expected + ") — ver ARCHITECTURE.md sección 2"));
        }
    }

    private void diagnoseUnresolvedReferences(List<PlanEntry> entries, String dotted, ClassSymbols symbols) {
        for (String referenced : new java.util.TreeSet<>(symbols.referencedClasses())) {
            if (index.find(referenced).isEmpty()) {
                entries.add(PlanEntry.warning(dotted, "referencia no resuelta: " + referenced.replace('/', '.')
                        + " (ni en el JAR de entrada ni en el classpath declarado)"));
            }
        }
        for (var ref : new java.util.TreeSet<>(symbols.references())) {
            if (index.find(ref.owner()).isEmpty()) continue;
            var owners = new ArrayList<String>();
            owners.add(ref.owner());
            if (!ref.name().equals("<init>")) owners.addAll(hierarchy.resolveAncestors(ref.owner()).ancestorChain());
            boolean found = owners.stream().flatMap(n -> index.find(n).stream())
                    .flatMap(c -> c.members().stream())
                    .anyMatch(m -> m.name().equals(ref.name()) && m.descriptor().equals(ref.descriptor()));
            if (!found) entries.add(PlanEntry.warning(dotted, "miembro no resuelto (targetRelease="
                    + config.targetRelease() + "): " + ref.owner() + "." + ref.name() + ref.descriptor()));
        }
    }
}
