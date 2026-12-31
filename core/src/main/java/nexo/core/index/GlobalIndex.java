package nexo.core.index;

import nexo.bytecode.ClassSymbols;
import nexo.bytecode.JarInventory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Índice global de clases (README, etapa "Resolver"): une las clases del JAR
 * de entrada con las de los JAR del classpath declarado, en un único mapa por
 * nombre interno. No distingue "origen" más allá de eso en Hito 1 — alcanza
 * para resolver jerarquía y colisiones; no hace falta más todavía.
 */
public final class GlobalIndex {

    private final Map<String, ClassSymbols> all;
    private final java.util.Set<String> fromInputJar;

    private GlobalIndex(Map<String, ClassSymbols> all, java.util.Set<String> fromInputJar) {
        this.all = all;
        this.fromInputJar = fromInputJar;
    }

    /**
     * Construye un índice directamente desde datos en memoria, sin leer JAR.
     * Pensado para tests del índice/jerarquía/planificador que no necesitan
     * ejercitar la lectura de bytecode real (ver ClassSymbolReaderTest para eso).
     */
    public static GlobalIndex of(Map<String, ClassSymbols> all, java.util.Set<String> fromInputJar) {
        return new GlobalIndex(new LinkedHashMap<>(all), new java.util.HashSet<>(fromInputJar));
    }

    public static GlobalIndex build(Path inputJar, List<Path> classpathJars, int targetRelease) throws IOException {
        Map<String, ClassSymbols> all = new LinkedHashMap<>();

        JarInventory input = JarInventory.read(inputJar);
        all.putAll(input.classesByInternalName());
        java.util.Set<String> fromInputJar = new java.util.HashSet<>(input.classesByInternalName().keySet());

        for (Path cp : classpathJars) {
            JarInventory dep = JarInventory.read(cp);
            for (var entry : dep.classesByInternalName().entrySet()) {
                // Una clase del classpath nunca pisa una clase del JAR de entrada:
                // el programa que estamos transformando manda.
                all.putIfAbsent(entry.getKey(), entry.getValue());
            }
        }

        PlatformIndex.resolve(targetRelease, all);
        return new GlobalIndex(all, fromInputJar);
    }

    /** Names referenced by any indexed class outside the application. */
    public java.util.Set<String> externalReferences() {
        var names = new java.util.HashSet<String>();
        all.forEach((name, cls) -> {
            if (!isFromInputJar(name)) {
                for (var ref : cls.referencedClasses()) if (isFromInputJar(ref)) names.add(ref);
            }
        });
        return names;
    }

    public Optional<ClassSymbols> find(String internalName) {
        return Optional.ofNullable(all.get(internalName));
    }

    public boolean isFromInputJar(String internalName) {
        return fromInputJar.contains(internalName);
    }

    public Map<String, ClassSymbols> classesFromInputJar() {
        Map<String, ClassSymbols> result = new LinkedHashMap<>();
        // TreeMap de salida: orden alfabético estable, no el de iteración de un HashSet
        // (ver ARCHITECTURE.md, sección 7 — determinismo).
        new java.util.TreeMap<>(all).forEach((name, symbols) -> {
            if (fromInputJar.contains(name)) {
                result.put(name, symbols);
            }
        });
        return result;
    }
}
