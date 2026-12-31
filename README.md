# Nexo

**Different representation. Same essence.**

¿Cuánto puede cambiar la representación de un programa sin alterar aquello que lo define?

Nexo investiga esa pregunta sobre la JVM. El primer paso es explicar qué nombres internos de un JAR podrían cambiar y qué contratos obligan a conservarlos.

## Inspección y transformación

El comando `inspect` analiza el JAR sin ejecutar su código ni escribir cambios. El plan muestra las decisiones de conservación (`KEEP`), los nombres propuestos (`RENAME`) y los diagnósticos (`WARN`). El comando `build` aplica el plan sobre una copia. `retrace` recupera los nombres originales en una traza de Java.

### Probar la demo

Usá un JDK 21 completo. La primera compilación requiere acceso a la distribución de Gradle y a Maven Central.

```sh
./gradlew clean check :examples:demo:jar :cli:installDist
java -jar examples/demo/build/libs/demo.jar
./cli/build/install/nexo/bin/nexo inspect --config examples/demo/nexo.json
./cli/build/install/nexo/bin/nexo build --config examples/demo/nexo.json
java -Xverify:all -jar examples/demo/build/nexo/demo-obf.jar
```

En Windows usá `gradlew.bat` y `cli\build\install\nexo\bin\nexo.bat`. Para empaquetar la CLI con sus dependencias ejecutá `./gradlew :cli:distZip` y buscá el ZIP en `cli/build/distributions/`.

### Reconstruir una excepción

Después de ejecutar el ejemplo, provocá el fallo intencional de la demo. El primer comando termina con código 1 y deja la traza en `error.log`.

```sh
java -jar examples/demo/build/nexo/demo-obf.jar error 2> error.log
./cli/build/install/nexo/bin/nexo retrace --mapping examples/demo/build/nexo/mapping.json --trace error.log --jar examples/demo/build/nexo/demo-obf.jar
```

Buscá `Precios.descuento` en la salida. El comando lee texto UTF-8 y escribe la traza reconstruida en stdout. Si el SHA-256 del JAR transformado difiere del registrado en el mapa, devuelve 1 sin imprimir una traza. Si solo tenés el mapa y el log, omití `--jar`. Recibirás una advertencia en stderr.

Los nombres se recuperan incluso con `Unknown Source`. Solo se muestran los números de línea presentes en la traza. Conservá los mapas de cada versión en un lugar privado.

### Inspeccionar otro JAR

Copiá [la configuración de ejemplo](examples/demo/nexo.json). Las rutas de entrada y de los JAR del classpath se resuelven desde el JSON. Declarar `targetRelease` (17 o 21) es obligatorio. Usá nombres exactos o el sufijo `.**` para incluir subpaquetes. Las reglas `keep` tienen prioridad sobre `include`.

Por defecto se renombran métodos privados. Para habilitar también campos privados compatibles, configurá `rename.privateFields` en `true`. Conservá con `keep` las clases que se consultan por nombre mediante reflexión o frameworks.

`build` requiere un directorio de salida nuevo y rechaza los diagnósticos WARN. Usá JAR convencionales sin firmas, módulos, versiones múltiples ni JAR anidados. La demo deja en `examples/demo/build/nexo/` el JAR transformado, `report.json` y `mapping.json`. Guardá el mapa en privado junto con la versión de la aplicación. Para repetir el proceso elegí otro `outputDir`.

Una advertencia indica que el análisis puede estar incompleto. Un plan sin advertencias tampoco prueba equivalencia funcional. Consultá los [límites del análisis](ARCHITECTURE.md) antes de interpretar el resultado.

[Principios](PHILOSOPHY.md) · [Hoja de ruta](ROADMAP.md)
