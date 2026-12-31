package nexo.core.index;

import nexo.bytecode.ClassSymbolReader;
import nexo.bytecode.ClassSymbols;

import java.io.IOException;
import java.lang.module.ModuleFinder;
import java.net.URI;
import java.nio.file.*;
import java.util.*;

/** Loads signatures, never application classes. Requires a full JDK 21 for release 17. */
final class PlatformIndex {
    static void resolve(int release, Map<String, ClassSymbols> index) throws IOException {
        if (Runtime.version().feature() != 21) throw new IOException("Nexo requiere JDK 21");
        if (release == 21) {
            var modules = new HashMap<String, Path>();
            var root = FileSystems.getFileSystem(URI.create("jrt:/")).getPath("/modules");
            for (var ref : ModuleFinder.ofSystem().findAll()) {
                var module = ref.descriptor();
                for (var exp : module.exports()) {
                    if (!exp.isQualified()) modules.put(exp.source().replace('.', '/'), root.resolve(module.name()));
                }
            }
            populate(index, name -> {
                int slash = name.lastIndexOf('/');
                if (slash < 0) return null;
                var module = modules.get(name.substring(0, slash));
                return module == null ? null : module.resolve(name + ".class");
            });
        } else if (release == 17) {
            var archive = Path.of(System.getProperty("java.home"), "lib", "ct.sym");
            if (!Files.isRegularFile(archive)) throw new IOException("targetRelease=17 requiere JDK 21 con lib/ct.sym");
            try (var fs = FileSystems.newFileSystem(archive)) {
                var files = new HashMap<String, Path>();
                try (var paths = Files.walk(fs.getPath("/"))) {
                    // ct.sym stores shared signatures in release groups. H = 17 in base 36.
                    paths.filter(p -> p.getNameCount() >= 3 && p.getName(0).toString().contains("H")
                            && p.toString().endsWith(".sig")).forEach(p -> {
                        var relative = p.subpath(2, p.getNameCount()).toString();
                        files.put(relative.substring(0, relative.length() - 4), p);
                    });
                }
                if (!files.containsKey("java/lang/Object")) throw new IOException("ct.sym sin firmas de Java 17");
                populate(index, files::get);
            }
        } else throw new IOException("targetRelease inválido: " + release);
    }

    private static void populate(Map<String, ClassSymbols> index,
                                 java.util.function.Function<String, Path> source) throws IOException {
        var queue = new ArrayDeque<String>();
        for (var cls : index.values()) queue.addAll(cls.referencedClasses());
        var seen = new HashSet<>(index.keySet());
        while (!queue.isEmpty()) {
            String name = queue.remove();
            if (!seen.add(name)) continue;
            Path path = source.apply(name);
            if (path == null || !Files.isRegularFile(path)) continue;
            try (var in = Files.newInputStream(path)) {
                ClassSymbols cls = ClassSymbolReader.read(in, true);
                index.put(name, cls);
                queue.addAll(cls.referencedClasses());
            }
        }
    }
}
