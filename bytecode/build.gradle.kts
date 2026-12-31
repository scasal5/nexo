// Lectura de JAR y adaptadores ASM. Es el único módulo que depende de ASM
// directamente — core y cli trabajan con los tipos propios que este módulo expone,
// no con tipos de ASM, para no acoplar el resto del motor a una librería puntual
// (ver PHILOSOPHY.md, "Independencia tecnológica").
dependencies {
    implementation(libs.asm)
    implementation(libs.asm.tree)
    implementation(libs.asm.commons)
    implementation(libs.asm.util)
    implementation(libs.asm.analysis)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}
