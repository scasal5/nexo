package nexo.bytecode;

import nexo.bytecode.ClassSymbols.Reference;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.CheckClassAdapter;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.jar.*;
import java.util.function.Supplier;
import java.util.zip.ZipOutputStream;

/** Rewrite symbolic references in the entire archive, including callers outside include. */
public final class JarTransformer {
    private JarTransformer() {}

    public static void write(Path input, Path output, Map<Reference, String> names,
                             boolean preserveLines, Set<String> included, boolean locals,
                             boolean expressions, Supplier<Supplier<String>> allocator,
                             Set<String> dropClasses, Set<Reference> dropMethods) throws IOException {
        var remapper = new Remapper() {
            @Override public String mapFieldName(String owner, String name, String descriptor) {
                return names.getOrDefault(new Reference(owner, name, descriptor), name);
            }
            @Override public String mapMethodName(String owner, String name, String descriptor) {
                return names.getOrDefault(new Reference(owner, name, descriptor), name);
            }
        };
        try (var jar = new JarFile(input.toFile(), false);
             var out = new ZipOutputStream(Files.newOutputStream(output, StandardOpenOption.CREATE_NEW))) {
            var entries = jar.stream().sorted(Comparator.comparing((JarEntry e) ->
                    !e.getName().equals(JarFile.MANIFEST_NAME)).thenComparing(JarEntry::getName)).toList();
            for (var entry : entries) {
                String path = entry.getName();
                String upper = path.toUpperCase(Locale.ROOT);
                if (jar.isMultiRelease() || upper.startsWith("META-INF/VERSIONS/")
                        || upper.equals("MODULE-INFO.CLASS") || upper.endsWith(".JAR")
                        || upper.matches("META-INF/([^/]+[.](SF|RSA|DSA|EC)|SIG-[^/]+)")) {
                    throw new IOException("Formato de JAR no admitido: " + path);
                }
                if (path.endsWith(".class") && dropClasses.contains(path.substring(0, path.length() - 6))) {
                    continue;
                }
                var dest = new JarEntry(path);
                dest.setTimeLocal(LocalDateTime.of(2000, 1, 1, 0, 0));
                out.putNextEntry(dest);
                try (var in = jar.getInputStream(entry)) {
                    if (path.endsWith(".class")) {
                        boolean selected = included.contains(path.substring(0, path.length() - 6));
                        out.write(transform(in, remapper, preserveLines, selected && locals,
                                selected && expressions, allocator, dropMethods));
                    } else {
                        in.transferTo(out);
                    }
                } catch (RuntimeException | AnalyzerException ex) {
                    throw new IOException("Clase inválida en " + path + ": " + ex.getMessage(), ex);
                }
                out.closeEntry();
            }
        }
    }

    private static byte[] transform(InputStream in, Remapper remapper, boolean lines, boolean locals,
                                    boolean expressions, Supplier<Supplier<String>> allocator, Set<Reference> dropMethods)
            throws IOException, AnalyzerException {
        var node = new ClassNode();
        new ClassReader(in).accept(new ClassRemapper(node, remapper), 0);
        // Removed members have no rename mapping, so their names still match the original keys.
        if (!dropMethods.isEmpty()) {
            node.methods.removeIf(m -> dropMethods.contains(new Reference(node.name, m.name, m.desc)));
        }
        if (!lines) {
            for (var method : node.methods) {
                for (var insn : method.instructions.toArray()) {
                    if (insn instanceof org.objectweb.asm.tree.LineNumberNode) method.instructions.remove(insn);
                }
            }
        }
        for (var method : node.methods) {
            if (locals && (node.access & Opcodes.ACC_RECORD) == 0) {
                MethodOptions.renameLocals(method, allocator.get());
            }
            if (expressions) MethodOptions.expandIntegers(method);
        }
        var writer = new ClassWriter(expressions ? ClassWriter.COMPUTE_MAXS : 0);
        node.accept(writer);
        byte[] result = writer.toByteArray();
        var check = new ClassNode();
        new ClassReader(result).accept(new CheckClassAdapter(check, false), 0);
        for (var method : check.methods) {
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0) {
                new Analyzer<>(new BasicVerifier()).analyze(check.name, method);
            }
        }
        return result;
    }
}
