package nexo.bytecode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Etapa "Inventariar" (ver README): lee manifiesto, clases y recursos de un JAR
 * sin ejecutar la aplicación. No decide nada — solo reporta lo que encuentra.
 */
public final class JarInventory {

    private final Manifest manifest;
    private final Map<String, ClassSymbols> classesByInternalName;
    private final List<String> resourceEntries;
    private final List<String> duplicateEntries;

    private JarInventory(
            Manifest manifest,
            Map<String, ClassSymbols> classesByInternalName,
            List<String> resourceEntries,
            List<String> duplicateEntries) {
        this.manifest = manifest;
        this.classesByInternalName = classesByInternalName;
        this.resourceEntries = resourceEntries;
        this.duplicateEntries = duplicateEntries;
    }

    public static JarInventory read(Path jarPath) throws IOException {
        Map<String, ClassSymbols> classes = new LinkedHashMap<>();
        List<String> resources = new ArrayList<>();
        List<String> duplicates = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();

        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            Manifest manifest = jarFile.getManifest();

            var entries = jarFile.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                if (!seen.add(entry.getName())) {
                    throw new IOException("Entrada duplicada: " + entry.getName());
                }
                if (entry.getName().endsWith(".class")) {
                    try (InputStream in = jarFile.getInputStream(entry)) {
                        ClassSymbols symbols = ClassSymbolReader.read(in);
                        if (!entry.getName().equals(symbols.internalName() + ".class")) {
                            throw new IOException("Ruta de clase no compatible: " + entry.getName());
                        }
                        classes.put(symbols.internalName(), symbols);
                    }
                } else if (!entry.getName().equals("META-INF/MANIFEST.MF")) {
                    resources.add(entry.getName());
                }
            }

            return new JarInventory(manifest, classes, resources, duplicates);
        }
    }

    public Manifest manifest() {
        return manifest;
    }

    public Map<String, ClassSymbols> classesByInternalName() {
        return classesByInternalName;
    }

    public List<String> resourceEntries() {
        return resourceEntries;
    }

    /** Entradas duplicadas detectadas al leer el JAR (ver README, "Inventariar"). */
    public List<String> duplicateEntries() {
        return duplicateEntries;
    }
}
