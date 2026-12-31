package nexo.core.plan;

import nexo.bytecode.ClassSymbols;
import nexo.bytecode.MemberKind;
import nexo.bytecode.MemberSymbol;
import nexo.core.config.NexoConfig;
import nexo.core.index.GlobalIndex;
import nexo.core.rules.RuleSet;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Reproduce, con ClassSymbols construidos a mano (sin compilar bytecode real:
 * no hace falta para probar la lógica del planificador), el riesgo documentado
 * en ARCHITECTURE.md sección 3: un nombre renombrado no puede colisionar con
 * un miembro heredado, ni siquiera cuando el heredado tiene otro descriptor.
 */
class InspectionPlannerTest {

    @Test
    void elPrimerNombreDisponibleSeSaltaSiColisionaConUnMiembroHeredado() {
        ClassSymbols base = new ClassSymbols(
                "test/Base",
                "java/lang/Object",
                List.of(),
                65,
                List.of(new MemberSymbol(MemberKind.METHOD, "a", "(I)I", Modifier.PUBLIC, false, false)),
                Set.of());

        ClassSymbols derived = new ClassSymbols(
                "test/Derived",
                "test/Base",
                List.of(),
                65,
                List.of(
                        new MemberSymbol(MemberKind.METHOD, "<init>", "()V", Modifier.PRIVATE, false, false),
                        new MemberSymbol(MemberKind.METHOD, "descuento", "(I)I", Modifier.PRIVATE, false, false),
                        new MemberSymbol(MemberKind.METHOD, "descuento", "(II)I", Modifier.PRIVATE, false, false)),
                Set.of("test/Base"));

        GlobalIndex index = GlobalIndex.of(
                Map.of("test/Base", base, "test/Derived", derived),
                Set.of("test/Derived")); // Base viene del "classpath", Derived es el JAR de entrada

        RuleSet rules = new RuleSet(List.of("test.**"), List.of());
        NexoConfig config = new NexoConfig(
                1, Path.of("x"), Path.of("y"), List.of(), 21,
                List.of("test.**"), List.of(),
                new NexoConfig.RenameConfig(true, false), true, Path.of("."));

        List<PlanEntry> plan = new InspectionPlanner(index, rules, config).plan("no.hay.main");

        List<PlanEntry> renames = plan.stream().filter(p -> p.kind() == PlanEntry.Kind.RENAME).toList();
        assertEquals(2, renames.size());

        assertFalse(renames.stream().anyMatch(r -> "a".equals(r.plannedName())),
                "'a' colisiona con el método heredado de Base y nunca debe asignarse");

        // Las dos sobrecargas de 'descuento' deben recibir nombres finales distintos
        // entre sí (ver ARCHITECTURE.md, sección 4: eso es lo que desambigua retrace).
        assertEquals(2, renames.stream().map(PlanEntry::plannedName).distinct().count());
    }
}
