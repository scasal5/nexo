package nexo.core.rules;

import java.util.List;
import java.util.Optional;

/**
 * include/keep tal como los describe el README: nombres con puntos, sufijo
 * ".**" para subpaquetes, regla exacta para una clase puntual. "keep" tiene
 * prioridad sobre "include" — se evalúa primero, siempre.
 */
public final class RuleSet {

    private final List<String> include;
    private final List<String> keep;

    public RuleSet(List<String> include, List<String> keep) {
        this.include = List.copyOf(include);
        this.keep = List.copyOf(keep);
    }

    public enum Kind { KEEP, INCLUDE, NONE }

    public record Decision(Kind kind, String matchedRule) {
        static final Decision NONE = new Decision(Kind.NONE, null);
    }

    /** @param dottedClassName nombre de clase con puntos, ej. "com.demo.core.Precios" */
    public Decision classify(String dottedClassName) {
        Optional<String> keepMatch = firstMatch(keep, dottedClassName);
        if (keepMatch.isPresent()) {
            return new Decision(Kind.KEEP, keepMatch.get());
        }
        Optional<String> includeMatch = firstMatch(include, dottedClassName);
        if (includeMatch.isPresent()) {
            return new Decision(Kind.INCLUDE, includeMatch.get());
        }
        return Decision.NONE;
    }

    private static Optional<String> firstMatch(List<String> rules, String dottedClassName) {
        for (String rule : rules) {
            if (matches(rule, dottedClassName)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    private static boolean matches(String rule, String dottedClassName) {
        if (rule.endsWith(".**")) {
            String prefix = rule.substring(0, rule.length() - 2); // deja el '.' final
            return dottedClassName.startsWith(prefix);
        }
        return rule.equals(dottedClassName);
    }
}
