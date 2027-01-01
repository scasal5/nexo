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
    implementation(libs.gson)
    implementation(libs.cfr)
    implementation(project(":bytecode"))

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

// External fixture only. Never bundled with the CLI.
dependencies {
    testImplementation("org.apache.commons:commons-csv:1.9.0")
}

tasks.test {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
