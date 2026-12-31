package nexo.cli;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** Reconstruct JVM frames only. Preserve messages, line endings and unknown frames. */
final class RetraceCommand {
    static final String USAGE = "Uso: nexo retrace --mapping <mapping.json> --trace <error.log> [--jar <salida.jar>]";
    private static final Pattern FRAME = Pattern.compile(
            "(?m)^[\\t ]*at[\\t ]+([^\\s(]+)\\([^\\r\\n]*\\)[\\t ]*$");

    void run(String[] args, PrintStream out, PrintStream err) throws IOException {
        Map<String, Path> paths = new HashMap<>();
        for (int i = 1; i < args.length; i += 2) {
            if (!Set.of("--mapping", "--trace", "--jar").contains(args[i]) || i + 1 >= args.length
                    || args[i + 1].isBlank() || args[i + 1].startsWith("--")
                    || paths.putIfAbsent(args[i], Path.of(args[i + 1])) != null) {
                throw new IOException(USAGE);
            }
        }
        if (!paths.containsKey("--mapping") || !paths.containsKey("--trace")) throw new IOException(USAGE);
        Mapping map = Mapping.read(paths.get("--mapping"));
        if (paths.containsKey("--jar")) {
            if (!map.jarSha256().equalsIgnoreCase(Mapping.digest(paths.get("--jar")))) {
                throw new IOException("SHA-256 incorrecto: el JAR no corresponde al mapa");
            }
        } else {
            err.println("Aviso: mapa sin verificar. Indicá --jar con el JAR transformado para validar el SHA-256.");
        }
        out.print(restore(Files.readString(paths.get("--trace")), map.entries()));
    }

    static String restore(String trace, List<Mapping.Change> entries) {
        Map<String, List<Mapping.Change>> methods = new HashMap<>();
        for (var entry : entries) {
            if (!entry.descriptor().startsWith("(")) continue; // fields have no stack frames
            String key = entry.owner() + "." + entry.renamed();
            methods.computeIfAbsent(key, unused -> new ArrayList<>()).add(entry);
        }

        var matcher = FRAME.matcher(trace);
        var result = new StringBuilder(trace.length());
        int offset = 0;
        while (matcher.find()) {
            String frame = matcher.group(1);
            // A JVM frame can include a class loader and a module@version prefix.
            String key = frame.substring(frame.lastIndexOf('/') + 1);
            var candidates = methods.get(key);
            if (candidates == null) continue;
            if (candidates.size() == 1) {
                int start = matcher.start(1) + frame.lastIndexOf('.') + 1;
                result.append(trace, offset, start).append(candidates.getFirst().name());
                offset = matcher.end(1);
            } else {
                var signatures = new TreeSet<String>();
                for (var c : candidates) signatures.add(c.name() + c.descriptor());
                result.append(trace, offset, matcher.end()).append(" [ambiguo: ")
                        .append(String.join(", ", signatures)).append(']');
                offset = matcher.end();
            }
        }
        return result.append(trace, offset, trace.length()).toString();
    }
}
