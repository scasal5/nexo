// Aplicación mínima con un caso de éxito y otro de error (README, "Diseño del motor").
// No depende de ningún módulo de Nexo: es la entrada de prueba que Nexo va a leer,
// no código que use el motor.
plugins {
    application
}

application {
    mainClass.set("com.demo.Main")
}

tasks.jar {
    manifest { attributes["Main-Class"] = "com.demo.Main" }
}
