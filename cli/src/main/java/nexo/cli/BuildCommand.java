package nexo.cli;

import com.google.gson.GsonBuilder;
import nexo.bytecode.ClassSymbols.Reference;
import nexo.bytecode.JarTransformer;
import nexo.core.config.ConfigParser;
import nexo.core.config.NexoConfig;
import nexo.core.plan.PlanEntry;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

final class BuildCommand {
    private record Change(String owner, String name, String descriptor, String renamed) {}
    private record Mapping(int schemaVersion, int targetRelease, String inputSha256,
                           String jarSha256, List<Change> entries) {}
    private record Report(int classes, int renamed, int kept, long inputBytes, long outputBytes) {}

    void run(Path configFile, PrintStream out) throws IOException {
        var config = ConfigParser.parseFile(configFile);
        Path dir = config.outputDir();
        if (Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) throw new IOException("La salida ya existe: " + dir);
        String original = digest(config.input());
        var analysis = InspectCommand.analyze(config);
        requireResolved(analysis);
        var names = new TreeMap<Reference, String>();
        var changes = new ArrayList<Change>();
        for (var decision : analysis.plan()) {
            if (decision.kind() != PlanEntry.Kind.RENAME) continue;
            var ref = decision.member();
            names.put(ref, decision.plannedName());
            changes.add(new Change(ref.owner().replace('/', '.'), ref.name(), ref.descriptor(),
                    decision.plannedName()));
        }

        Files.createDirectories(dir.getParent());
        Path stage = Files.createTempDirectory(dir.getParent(), ".nexo-");
        String filename = config.input().getFileName().toString().replaceFirst("(?i)[.]jar$", "") + "-obf.jar";
        Path jar = stage.resolve(filename);
        try {
            JarTransformer.write(config.input(), jar, Map.copyOf(names), config.preserveLineNumbers());
            var result = InspectCommand.analyze(new NexoConfig(config.schemaVersion(), jar, dir,
                    config.classpath(), config.targetRelease(), config.include(), config.keep(),
                    config.rename(), config.preserveLineNumbers(), config.configDir()));
            requireResolved(result);
            if (result.count() != analysis.count() || !original.equals(digest(config.input()))) {
                throw new IOException("La entrada cambió durante el proceso");
            }
            var json = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
            var mapping = new Mapping(1, config.targetRelease(), original, digest(jar), List.copyOf(changes));
            var report = new Report(result.count(), names.size(), analysis.plan().size() - names.size(),
                    Files.size(config.input()), Files.size(jar));
            Files.writeString(stage.resolve("mapping.json"), json.toJson(mapping) + "\n");
            Files.writeString(stage.resolve("report.json"), json.toJson(report) + "\n");
            // Same parent, no REPLACE_EXISTING. Never remove an existing user directory.
            Files.move(stage, dir);
        } finally {
            if (Files.exists(stage)) {
                Files.deleteIfExists(jar);
                Files.deleteIfExists(stage.resolve("mapping.json"));
                Files.deleteIfExists(stage.resolve("report.json"));
                Files.deleteIfExists(stage);
            }
        }
        out.println("JAR: " + dir.resolve(filename));
        out.println("Miembros renombrados: " + names.size() + " · Mapa: " + dir.resolve("mapping.json"));
    }

    private static void requireResolved(InspectCommand.Analysis analysis) throws IOException {
        for (var entry : analysis.plan()) {
            if (entry.kind() == PlanEntry.Kind.WARNING) throw new IOException(entry.toString());
        }
    }

    private static String digest(Path path) throws IOException {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            try (var in = new DigestInputStream(Files.newInputStream(path), digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
