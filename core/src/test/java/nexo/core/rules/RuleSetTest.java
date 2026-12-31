package nexo.core.rules;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RuleSetTest {

    @Test
    void keepTienePrioridadSobreInclude() {
        // Mismo paquete en include y en keep: keep tiene que ganar siempre
        // (README: "Las reglas keep tienen prioridad sobre include").
        RuleSet rules = new RuleSet(
                List.of("com.demo.**"),
                List.of("com.demo.api.**"));

        assertEquals(RuleSet.Kind.KEEP, rules.classify("com.demo.api.Factura").kind());
        assertEquals(RuleSet.Kind.INCLUDE, rules.classify("com.demo.core.Precios").kind());
        assertEquals(RuleSet.Kind.NONE, rules.classify("otropaquete.Clase").kind());
    }

    @Test
    void sufijoDobleAsteriscoIncluyeSubpaquetes() {
        RuleSet rules = new RuleSet(List.of("com.demo.**"), List.of());

        assertEquals(RuleSet.Kind.INCLUDE, rules.classify("com.demo.Main").kind());
        assertEquals(RuleSet.Kind.INCLUDE, rules.classify("com.demo.core.sub.Hondo").kind());
        assertEquals(RuleSet.Kind.NONE, rules.classify("com.demooo.Otra").kind(),
                "el prefijo debe cortar en un punto, no en cualquier substring");
    }

    @Test
    void reglaExactaNoAfectaOtrasClasesDelPaquete() {
        RuleSet rules = new RuleSet(List.of(), List.of("com.demo.Main"));

        assertEquals(RuleSet.Kind.KEEP, rules.classify("com.demo.Main").kind());
        assertEquals(RuleSet.Kind.NONE, rules.classify("com.demo.Otra").kind());
    }
}
