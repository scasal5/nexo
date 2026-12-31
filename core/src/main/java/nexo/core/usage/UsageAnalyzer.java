package nexo.core.usage;

import nexo.bytecode.ClassSymbols.Reference;
import nexo.core.config.NexoConfig;
import nexo.core.index.GlobalIndex;
import nexo.core.plan.InspectionPlanner;
import nexo.core.plan.PlanEntry;
import nexo.core.rules.RuleSet;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.jar.*;

/** Advisory class graph and private method reference counts. Never a deletion plan. */
public final class UsageAnalyzer {
    private UsageAnalyzer() {}

    public record Finding(String kind, String name, String reason) {}
    public record Report(int schemaVersion, long inputBytes, int classes, int reachedClasses,
                         int classCandidates, int methodCandidates, List<Finding> candidates,
                         List<Finding> resources, List<String> warnings) {}

    public static Report analyze(NexoConfig config) throws IOException {
        var index = GlobalIndex.build(config.input(), config.classpath(), config.targetRelease());
        var classes = index.classesFromInputJar();
        var rules = new RuleSet(config.include(), config.keep());
        var roots = index.externalReferences();
        var protectedClasses = new HashSet<String>(roots);
        var warnings = new TreeSet<String>();
        var literals = new HashSet<String>();
        var references = new HashSet<Reference>();
        for (var cls : classes.values()) {
            if (cls.hints().dynamicLookup()) {
                warnings.add(cls.internalName().replace('/', '.') + " · Consulta dinámica sin literal inmediato");
            }
            literals.addAll(cls.hints().literals());
            references.addAll(cls.references());
        }
        var resources = new ArrayList<Finding>();
        String main;
        try (var jar = new JarFile(config.input().toFile(), false)) {
            var manifest = jar.getManifest();
            main = manifest == null ? null : manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS);
            if (main == null || !classes.containsKey(main.replace('.', '/'))) {
                warnings.add("Main-Class ausente o desconocida. Se suspenden los candidatos.");
                main = "";
            } else {
                protectedClasses.add(main.replace('.', '/'));
            }
            for (var entry : jar.stream().filter(e -> !e.isDirectory() && !e.getName().endsWith(".class"))
                    .sorted(Comparator.comparing(JarEntry::getName)).toList()) {
                var path = entry.getName();
                if (path.equals(JarFile.MANIFEST_NAME)) continue;
                if (path.startsWith("META-INF/services/")) {
                    protectedClasses.add(path.substring("META-INF/services/".length()).replace('.', '/'));
                    try (var reader = new BufferedReader(new InputStreamReader(jar.getInputStream(entry),
                            StandardCharsets.UTF_8))) {
                        for (String line; (line = reader.readLine()) != null;) {
                            String provider = line.split("#", 2)[0].strip();
                            if (!provider.isEmpty()) protectedClasses.add(provider.replace('.', '/'));
                        }
                    }
                    resources.add(new Finding("KEEP", path, "ServiceLoader"));
                } else {
                    boolean literal = literals.contains(path) || literals.contains("/" + path);
                    resources.add(new Finding(literal ? "KEEP" : "REVIEW", path,
                            literal ? "Ruta literal" : "Uso dinámico posible"));
                }
            }
        }

        // Reuse the planner's JVM exclusions regardless of the user's rename switches.
        var policy = new NexoConfig(config.schemaVersion(), config.input(), config.outputDir(),
                config.classpath(), config.targetRelease(), config.include(), config.keep(),
                new NexoConfig.RenameConfig(true, false), config.preserveLineNumbers(), config.configDir());
        var plan = new InspectionPlanner(index, rules, policy).plan(main);
        for (var item : plan) {
            if (item.kind() == PlanEntry.Kind.WARNING) warnings.add(item.subject() + " · " + item.reason());
        }
        for (var cls : classes.values()) {
            String name = cls.internalName();
            String dotted = name.replace('/', '.');
            if (rules.classify(dotted).kind() != RuleSet.Kind.INCLUDE || cls.hints().annotated()
                    || literals.contains(dotted) || literals.contains(name)
                    || cls.members().stream().anyMatch(m -> m.isStatic() && m.name().equals("main")
                    && m.descriptor().equals("([Ljava/lang/String;)V"))) {
                protectedClasses.add(name);
            }
            if (cls.hints().publicType()) roots.add(name);
        }
        roots.addAll(protectedClasses);
        roots.retainAll(classes.keySet());
        var reached = new HashSet<>(roots);
        var pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            for (String target : classes.get(pending.remove()).referencedClasses()) {
                if (classes.containsKey(target) && reached.add(target)) pending.add(target);
            }
        }

        var candidates = new ArrayList<Finding>();
        if (warnings.isEmpty()) {
            for (String name : classes.keySet()) {
                if (!reached.contains(name)) candidates.add(new Finding("CLASS", name.replace('/', '.'),
                        "Sin camino estático desde las raíces conocidas"));
            }
        }
        int classCount = candidates.size();
        if (warnings.isEmpty()) {
            for (var item : plan) {
                if (item.kind() != PlanEntry.Kind.RENAME) continue;
                var method = item.member();
                if (reached.contains(method.owner()) && !protectedClasses.contains(method.owner())
                        && !references.contains(method) && !literals.contains(method.name())) {
                    candidates.add(new Finding("PRIVATE_METHOD", item.subject(),
                            "Sin referencias simbólicas en el JAR"));
                }
            }
        }
        return new Report(1, Files.size(config.input()), classes.size(), reached.size(), classCount,
                candidates.size() - classCount, List.copyOf(candidates), List.copyOf(resources), List.copyOf(warnings));
    }
}
