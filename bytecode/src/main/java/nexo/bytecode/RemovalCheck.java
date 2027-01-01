package nexo.bytecode;

import nexo.bytecode.ClassSymbols.Reference;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.jar.JarFile;

/** Check the exact selection, including descriptors, annotations, signatures and nest metadata. */
public final class RemovalCheck {
    private RemovalCheck() {}

    public static void verify(Path input, Set<String> classes, Set<Reference> methods) throws IOException {
        try (var jar = new JarFile(input.toFile(), false)) {
            for (var entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                var node = new ClassNode();
                try (var stream = jar.getInputStream(entry)) {
                    new ClassReader(stream).accept(node, 0);
                }
                if (classes.contains(node.name)) continue;
                node.methods.removeIf(m -> methods.contains(new Reference(node.name, m.name, m.desc)));
                var guard = new Remapper() {
                    @Override public String map(String name) {
                        if (classes.contains(name)) throw new IllegalArgumentException(name);
                        return name;
                    }

                    @Override public String mapMethodName(String owner, String name, String desc) {
                        if (methods.contains(new Reference(owner, name, desc))) {
                            throw new IllegalArgumentException(owner + "." + name + desc);
                        }
                        return name;
                    }
                };
                try {
                    node.accept(new ClassRemapper(new ClassNode(), guard));
                } catch (IllegalArgumentException e) {
                    throw new IOException("shrink: " + node.name + " conserva una referencia a " + e.getMessage(), e);
                }
            }
        }
    }
}
