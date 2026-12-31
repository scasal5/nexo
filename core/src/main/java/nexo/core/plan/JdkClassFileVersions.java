package nexo.core.plan;

/**
 * Versión mayor de class file esperada para cada release soportado
 * (fórmula JVMS: 44 + N). Es la única verificación de targetRelease que
 * Hito 1 implementa realmente: una comprobación honesta y acotada contra
 * la versión de bytecode de cada clase, no una resolución completa de
 * superficie de API contra ct.sym — eso sigue marcado ❓ pendiente en
 * ARCHITECTURE.md, sección 2.
 */
final class JdkClassFileVersions {

    private JdkClassFileVersions() {
    }

    static int expectedMajorFor(int release) {
        return 44 + release;
    }
}
