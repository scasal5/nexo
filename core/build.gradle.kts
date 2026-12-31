// Índice global, reglas y plan de cambios. Sin dependencias externas propias:
// el parseo de nexo.json se resuelve con un lector interno acotado al schema
// documentado (ver nexo.core.config.ConfigParser) en vez de sumar una librería
// de JSON solo para un schema plano y conocido — se reevalúa si el schema crece.
dependencies {
    implementation(project(":bytecode"))

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}
