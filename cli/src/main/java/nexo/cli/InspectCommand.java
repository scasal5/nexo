package nexo.cli;

import nexo.core.config.ConfigParser;
import nexo.core.config.NexoConfig;
import nexo.core.index.GlobalIndex;
import nexo.core.plan.InspectionPlanner;
import nexo.core.plan.PlanEntry;
import nexo.core.rules.RuleSet;
import nexo.core.usage.UsageAnalyzer;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;

/** Etapa "Inspeccionar": imprime el plan, no escribe ningún archivo. */
final class InspectCommand {

    void run(Path configPath, PrintStream out) throws IOException {
        NexoConfig config = ConfigParser.parseFile(configPath);
        var result = analyze(config);
        var options = config.rename();
        if (options.locals() || options.integerExpressions()) {
            out.printf("Opciones: alphabet=%s locals=%s integerExpressions=%s (%d clases incluidas)%n",
                    options.alphabet(), options.locals(), options.integerExpressions(), result.included().size());
        }
        for (var removed : result.selection().removed()) {
            out.println("REMOVE  " + removed.name() + " · " + removed.reason());
        }
        for (PlanEntry entry : result.plan()) out.println(entry);
        out.printf("%n%d clase(s) en el JAR de entrada, %d línea(s) en el plan.%n",
                result.count(), result.plan().size() + result.selection().removed().size());
    }

    record Analysis(int count, List<PlanEntry> plan, java.util.Set<String> included,
                    UsageAnalyzer.Selection selection) {}

    static Analysis analyze(NexoConfig config) throws IOException {

        String mainClassDotted = readMainClass(config.input());

        GlobalIndex index = GlobalIndex.build(config.input(), config.classpath(), config.targetRelease());
        RuleSet rules = new RuleSet(config.include(), config.keep());
        InspectionPlanner planner = new InspectionPlanner(index, rules, config);

        var classes = index.classesFromInputJar();
        var included = new java.util.TreeSet<String>();
        for (var name : classes.keySet()) {
            var dotted = name.replace('/', '.');
            if (!dotted.equals(mainClassDotted) && rules.classify(dotted).kind() == RuleSet.Kind.INCLUDE) {
                included.add(name);
            }
        }
        var selection = UsageAnalyzer.select(config, index);
        included.removeAll(selection.classes());
        var plan = planner.plan(mainClassDotted).stream()
                .filter(entry -> entry.member() == null || !selection.removes(entry.member()))
                .toList();
        return new Analysis(classes.size(), plan, java.util.Set.copyOf(included), selection);
    }

    private static String readMainClass(Path jarPath) throws IOException {
        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            var manifest = jarFile.getManifest();
            if (manifest == null) {
                return "";
            }
            String mainClass = manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS);
            return mainClass == null ? "" : mainClass;
        }
    }
}
