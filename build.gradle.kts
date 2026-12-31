// Configuración común a todos los módulos. Deliberadamente mínima para Hito 1:
// toolchain fijo en JDK 21 (el README fija JDK 21 para ejecutar Nexo) y JUnit 5
// para test. Nada de plugins adicionales hasta que un módulo concreto los necesite.
subprojects {
    apply(plugin = "java")

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}
