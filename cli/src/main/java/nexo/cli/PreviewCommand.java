package nexo.cli;

import org.benf.cfr.reader.api.*;
import org.benf.cfr.reader.bytecode.analysis.parse.utils.Pair;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarFile;

/** Render a single compilation unit. Never execute the inspected application. */
final class PreviewCommand implements OutputSinkFactory {
    static final String USAGE = "Uso: nexo preview --jar <archivo.jar> --class <nombre.completo>";
    private final StringBuilder line = new StringBuilder();
    private boolean failed;

    void run(String[] args, PrintStream out) throws IOException {
        if (args.length != 5 || !"--jar".equals(args[1]) || !"--class".equals(args[3])) {
            throw new IOException(USAGE);
        }
        String entry = args[4].replace('.', '/') + ".class";
        try (var jar = new JarFile(Path.of(args[2]).toFile(), false)) {
            if (jar.getJarEntry(entry) == null) throw new IOException("Clase ausente: " + args[4]);
            new CfrDriver.Builder().withClassFileSource(new Source(jar)).withOutputSink(this)
                    .withOptions(Map.of("hideutf", "false", "comments", "false", "showversion", "false",
                            "silent", "true", "usenametable", "true"))
                    .build().analyse(List.of(entry));
        }
        if (failed || line.isEmpty()) throw new IOException("CFR no pudo representar " + args[4]);
        out.println(line.toString().strip());
    }

    @Override public List<SinkClass> getSupportedSinks(SinkType type, Collection<SinkClass> available) {
        if (type == SinkType.JAVA) return List.of(SinkClass.TOKEN_STREAM);
        if (type == SinkType.EXCEPTION) return List.of(SinkClass.STRING);
        return List.of();
    }

    @Override public <T> Sink<T> getSink(SinkType type, SinkClass kind) {
        return item -> {
            if (type == SinkType.EXCEPTION) failed = true;
            if (!(item instanceof SinkReturns.Token t) || t.getTokenType().isControl()) return;
            switch (t.getTokenType()) {
                case NEWLINE, WHITESPACE, COMMENT, EXPLICIT_INDENT -> {
                    if (!line.isEmpty() && line.charAt(line.length() - 1) != ' ') line.append(' ');
                }
                default -> line.append(t.getText().replace("\r", "\\r").replace("\n", "\\n"));
            }
        };
    }

    // Limit lookups to the supplied archive, without a filesystem fallback.
    private record Source(JarFile jar) implements ClassFileSource {
        @Override public void informAnalysisRelativePathDetail(String a, String b) {}
        @Override public Collection<String> addJar(String path) { return List.of(); }
        @Override public String getPossiblyRenamedPath(String path) { return path; }
        @Override public Pair<byte[], String> getClassFileContent(String path) throws IOException {
            var entry = jar.getJarEntry(path.replace('\\', '/'));
            if (entry == null) throw new FileNotFoundException(path);
            try (var in = jar.getInputStream(entry)) {
                return Pair.make(in.readAllBytes(), path);
            }
        }
    }
}
