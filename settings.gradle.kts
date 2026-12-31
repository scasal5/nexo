rootProject.name = "nexo"

// Hito 1 (Inspección): solo los módulos que este hito necesita.
// No se crean transforms/, verification/ ni integration-tests/ todavía —
// ver ROADMAP.md, Hito 2 y 3.
include("cli")
include("core")
include("bytecode")
include("examples:demo")

dependencyResolutionManagement {
    repositories { mavenCentral() }
}
