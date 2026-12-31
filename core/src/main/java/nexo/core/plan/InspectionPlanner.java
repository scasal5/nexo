package nexo.core.plan;

import nexo.bytecode.ClassSymbols;
import nexo.bytecode.MemberSymbol;
import nexo.bytecode.MemberKind;
import nexo.bytecode.ClassSymbols.Reference;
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

        // SerializedLambda records implementation method names, including method references.
        Set<Reference> protectedTargets = new LinkedHashSet<>();
        for (var cls : index.classesFromInputJar().values()) {
            if (cls.members().stream().anyMatch(m -> m.name().equals("$deserializeLambda$"))) {
                protectedTargets.addAll(cls.references());
            }
        }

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
            planRenamesForClass(entries, internalName, dotted, symbols, protectedTargets);
        }

        return List.copyOf(entries);
    }

    private void planRenamesForClass(
            List<PlanEntry> entries, String internalName, String dotted, ClassSymbols symbols,
            Set<Reference> protectedTargets) {
        var resolution = hierarchy.resolveAncestors(internalName);
        if (!resolution.unresolvedAncestors().isEmpty()) {
            entries.add(PlanEntry.warning(dotted, "jerarquía incompleta: " + resolution.unresolvedAncestors()));
            return;
        }
        boolean serializable = resolution.ancestorChain().contains("java/io/Serializable")
                || resolution.ancestorChain().contains("java/lang/Record");
        Set<String> forbidden = new LinkedHashSet<>(hierarchy.visibleInheritedMemberNames(internalName));
        for (MemberSymbol member : symbols.members()) forbidden.add(member.name());
        NameAllocator allocator = new NameAllocator(forbidden, config.rename().alphabet());
        var candidates = symbols.members().stream()
                .filter(MemberSymbol::isPrivate)
                .filter(m -> m.kind() == MemberKind.FIELD ? config.rename().privateFields()
                        : config.rename().privateMethods())
                .sorted(java.util.Comparator.comparing(MemberSymbol::name).thenComparing(MemberSymbol::descriptor))
                .toList();
        for (MemberSymbol member : candidates) {
            var ref = new Reference(internalName, member.name(), member.descriptor());
            String subject = dotted + "." + member.name() + member.descriptor();
            if (member.isSynthetic() || member.isBridge() || member.name().startsWith("<")
                    || java.lang.reflect.Modifier.isNative(member.access())
                    || protectedTargets.contains(ref)
                    || (serializable && member.kind() == MemberKind.FIELD)
                    || Set.of("writeObject", "readObject", "readObjectNoData", "writeReplace",
                              "readResolve", "$deserializeLambda$", "serialVersionUID",
                              "serialPersistentFields").contains(member.name())) {
                entries.add(PlanEntry.keep(subject, "contrato JVM o serialización"));
                continue;
            }
            entries.add(PlanEntry.rename(subject, "privado", allocator.next(), ref));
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
