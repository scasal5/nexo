# Nexo

**Different representation. Same essence.**

¿Cuánto puede cambiar la representación de un programa sin alterar aquello que lo define?

Nexo investiga esa pregunta sobre la JVM. El primer paso es explicar qué nombres internos de un JAR podrían cambiar y qué contratos obligan a conservarlos.

## Primera entrega · inspect

La CLI analiza el JAR sin ejecutar su código ni escribir cambios. El plan muestra las decisiones de conservación (`KEEP`), los nombres propuestos (`RENAME`) y los diagnósticos (`WARN`). La transformación y la reconstrucción de trazas quedan para los hitos siguientes. Los comandos `build` y `retrace` devuelven el código 2.

### Probar la demo

Usá un JDK 21 completo. La primera compilación requiere acceso a la distribución de Gradle y a Maven Central.

```sh
./gradlew clean check :examples:demo:jar :cli:installDist
java -jar examples/demo/build/libs/demo.jar
./cli/build/install/nexo/bin/nexo inspect --config examples/demo/nexo.json
```

En Windows usá `gradlew.bat` y `cli\build\install\nexo\bin\nexo.bat`. Para empaquetar la CLI con sus dependencias ejecutá `./gradlew :cli:distZip` y buscá el ZIP en `cli/build/distributions/`.

### Inspeccionar otro JAR

Copiá [la configuración de ejemplo](examples/demo/nexo.json). Las rutas de entrada y de los JAR del classpath se resuelven desde el JSON. Declarar `targetRelease` (17 o 21) es obligatorio. Usá nombres exactos o el sufijo `.**` para incluir subpaquetes. Las reglas `keep` tienen prioridad sobre `include`.

La vista previa solo propone cambios en métodos privados. Una advertencia indica que el análisis puede estar incompleto. Un plan sin advertencias tampoco prueba equivalencia funcional. Consultá los [límites del análisis](ARCHITECTURE.md) antes de interpretar el resultado.

[Principios](PHILOSOPHY.md) · [Hoja de ruta](ROADMAP.md)
