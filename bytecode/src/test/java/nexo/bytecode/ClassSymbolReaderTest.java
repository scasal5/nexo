package nexo.bytecode;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassSymbolReaderTest {

    @Test
    void leeSuperclaseMiembrosYReferencias() throws IOException {
        ClassSymbols symbols = readSelf(Fixture.class);

        assertEquals("nexo/bytecode/Fixture", symbols.internalName());
        assertEquals("java/io/Writer", symbols.superName());

        List<MemberSymbol> privados = symbols.members().stream()
                .filter(m -> m.kind() == MemberKind.METHOD && m.isPrivate())
                .toList();
        assertEquals(2, privados.size(), "las dos sobrecargas privadas de 'incrementar'");
        assertTrue(privados.stream().allMatch(m -> m.name().equals("incrementar")));
        // Mismo nombre, distinto descriptor: por eso la clave incluye el descriptor.
        assertTrue(privados.stream().allMatch(m -> m.descriptor().endsWith(")V")));

        assertTrue(symbols.referencedClasses().contains("java/io/Writer"),
                "la superclase debe quedar registrada como referencia");
    }

    private static ClassSymbols readSelf(Class<?> clazz) throws IOException {
        String resource = "/" + clazz.getName().replace('.', '/') + ".class";
        try (InputStream in = clazz.getResourceAsStream(resource)) {
            return ClassSymbolReader.read(in);
        }
    }
}
