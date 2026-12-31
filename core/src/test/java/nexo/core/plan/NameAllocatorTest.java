package nexo.core.plan;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NameAllocatorTest {

    @Test
    void secuenciaBasicaSinColisiones() {
        NameAllocator allocator = new NameAllocator(Set.of());
        assertEquals("a", allocator.next());
        assertEquals("b", allocator.next());
    }

    @Test
    void saltaNombresProhibidos() {
        // "a" está prohibido (ej. colisiona con un miembro heredado) — el
        // allocator tiene que saltarlo sin repetirlo ni reutilizarlo después.
        NameAllocator allocator = new NameAllocator(Set.of("a"));
        assertEquals("b", allocator.next());
        assertEquals("c", allocator.next());
    }

    @Test
    void nuncaRepiteUnNombreYaAsignadoEnLaMismaClase() {
        NameAllocator allocator = new NameAllocator(Set.of());
        String primero = allocator.next();
        String segundo = allocator.next();
        assertFalse(primero.equals(segundo));
    }
}
