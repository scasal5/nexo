// Comandos, configuración y códigos de salida. Sin parser de argumentos de
// terceros en 0.1: la superficie de la CLI en Hito 1 es un solo comando
// (inspect) con dos argumentos nombrados — no justifica una dependencia nueva
// todavía (ver PHILOSOPHY.md, "Eficiencia computacional" / evitar sobre-ingeniería).
plugins {
    application
}

application {
    mainClass.set("nexo.cli.Main")
    // El README fija el nombre de distribución "nexo" en los comandos de ejemplo
    // (./cli/build/install/nexo/bin/nexo); el módulo se llama "cli" por claridad
    // de estructura, pero la distribución instalada debe llamarse "nexo".
    applicationName = "nexo"
}

dependencies {
    implementation(project(":core"))
    implementation(project(":bytecode"))

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}
