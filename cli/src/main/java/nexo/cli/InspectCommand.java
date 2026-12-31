package nexo.cli;

import nexo.core.config.ConfigParser;
import nexo.core.config.NexoConfig;
import nexo.core.index.GlobalIndex;
import nexo.core.plan.InspectionPlanner;
import nexo.core.plan.PlanEntry;
import nexo.core.rules.RuleSet;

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
        for (PlanEntry entry : result.plan()) out.println(entry);
        out.printf("%n%d clase(s) en el JAR de entrada, %d línea(s) en el plan.%n",
                result.count(), result.plan().size());
    }

    record Analysis(int count, List<PlanEntry> plan) {}

    static Analysis analyze(NexoConfig config) throws IOException {

        String mainClassDotted = readMainClass(config.input());

        GlobalIndex index = GlobalIndex.build(config.input(), config.classpath(), config.targetRelease());
        RuleSet rules = new RuleSet(config.include(), config.keep());
        InspectionPlanner planner = new InspectionPlanner(index, rules, config);

        return new Analysis(index.classesFromInputJar().size(), planner.plan(mainClassDotted));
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
