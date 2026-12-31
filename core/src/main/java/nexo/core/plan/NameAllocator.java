package nexo.core.plan;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Genera nombres únicos por clase (decisión del usuario para 0.1, confirmada
 * en ARCHITECTURE.md sección 4). Secuencia determinista a, b, c, ..., z, aa,
 * ab, ... — nunca depende de un HashSet/HashMap sin orden (ver ARCHITECTURE.md,
 * sección 7).
 */
public final class NameAllocator {

    private final Set<String> forbidden;
    private final Set<String> allocatedThisClass = new LinkedHashSet<>();
    private final String letters;
    private int next = 0;

    public NameAllocator(Set<String> forbiddenNames) {
        this(forbiddenNames, "latin");
    }

    public NameAllocator(Set<String> forbiddenNames, String alphabet) {
        this.forbidden = Set.copyOf(forbiddenNames);
        this.letters = switch (alphabet) {
            case "latin" -> "abcdefghijklmnopqrstuvwxyz";
            case "arabic" -> "ابتثجحخدذرزسشصضطظعغفقكلمنهوي";
            case "chinese" -> "甲乙丙丁戊己庚辛壬癸天地玄黄宇宙洪荒日月星辰";
            default -> throw new IllegalArgumentException("Alfabeto desconocido: " + alphabet);
        };
    }

    public String next() {
        String candidate;
        do {
            candidate = sequence(next++);
        } while (forbidden.contains(candidate) || allocatedThisClass.contains(candidate));
        allocatedThisClass.add(candidate);
        return candidate;
    }

    /** a, b, ..., z, aa, ab, ..., az, ba, ... (como las columnas de una planilla). */
    private String sequence(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index;
        do {
            sb.append(letters.charAt(n % letters.length()));
            n = n / letters.length() - 1;
        } while (n >= 0);
        return sb.reverse().toString();
    }
}
