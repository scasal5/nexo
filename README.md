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

### Nombres en chino o árabe y vista compacta

Probá el [perfil de ejemplo](examples/demo/compact.json) después de compilar la demo:

```sh
./cli/build/install/nexo/bin/nexo build --config examples/demo/compact.json
./cli/build/install/nexo/bin/nexo preview --jar examples/demo/build/compact/demo-obf.jar --class com.demo.core.Precios
```

Opciones dentro de `rename`, compatibles con los archivos de configuración anteriores:

- `alphabet` admite `latin` (predeterminado), `arabic` o `chinese`. Usá una terminal UTF-8. Para guardar trazas Unicode en Windows con JDK 21, ejecutá la aplicación con `java -Dstderr.encoding=UTF-8 -jar demo-obf.jar 2> error.log` desde cmd.exe. Si el archivo ya contiene signos de interrogación en lugar de los nombres, `retrace` pierde esa información.
- `locals: true` cambia nombres de parámetros y variables en los metadatos de las clases incluidas, incluso en métodos públicos. Puede afectar frameworks que usan nombres por reflexión. Conservá esos contratos con `keep`. Se omiten records y métodos nativos, puente y sintéticos. Si faltan tablas de variables locales, el decompilador puede inventar nombres.
- `integerExpressions: true` representa cargas literales de enteros mediante aritmética JVM. Por ejemplo, 10 pasa a 1 + 5 + 6 - 2. Se mantienen los valores de campos constantes, anotaciones, claves de switch e incrementos iinc. Puede aumentar el tamaño del JAR y superar el límite de tamaño de métodos. Ambas opciones booleanas están desactivadas por defecto.

`preview` usa CFR 0.152 para mostrar una clase en una sola línea sin ejecutar la aplicación. Es una vista orientativa. Los decompiladores eligen su formato, pueden simplificar expresiones y mostrar nombres diferentes. El formato de la vista es independiente de `preserveLineNumbers`.

### Estado y evidencia

🧪 El [flujo probado en Linux y Windows](https://github.com/scasal5/nexo/actions/runs/53027584347) incluye la demo, reconstrucción de trazas y vista previa Unicode. Las etapas 0.1.0 y 0.1.1 de la [hoja de ruta](ROADMAP.md) están integradas.

🔒 El objetivo de 0.2.0 es identificar código que merece revisión sin eliminarlo. Medimos el tamaño real de entrada y salida de cada build en `report.json`.

❓ Las referencias desde otros programas, configuraciones y frameworks pueden quedar fuera del análisis. Consultá la [leyenda de evidencia](PHILOSOPHY.md) antes de interpretar los resultados.

### Buscar candidatos sin modificar el JAR

Con la demo compilada, ejecutá el siguiente comando. En Windows usá el lanzador `nexo.bat`.

```sh
./cli/build/install/nexo/bin/nexo unused --config examples/demo/nexo.json
```

🔒 `unused` imprime JSON en UTF-8 en la salida estándar. No ejecuta la aplicación, no crea `outputDir` y no modifica el plan de `build`. El informe usa las reglas de inclusión y conservación aunque el renombrado esté desactivado.

- `CLASS` identifica una clase que quedó fuera del recorrido estático.
- `PRIVATE_METHOD` identifica un método privado sin camino conocido desde los métodos conservados. Puede haber ciclos de llamadas entre candidatos.
- En `resources`, `KEEP` señala servicios o rutas literales reconocidas. `REVIEW` requiere revisión manual. Todos los recursos permanecen intactos.
- Revisá `warnings` antes de interpretar un resultado vacío. Si hay advertencias, las propuestas quedan suspendidas. El código de salida 0 indica que se generó el informe.

❓ Cada candidato requiere revisión. Un framework, una configuración externa o un complemento pueden usarlo en ejecución. Los contadores no predicen cuánto se ahorraría.

### Reducción opcional · v0.2.1

🔒 Sin `shrink` o con `"shrink": []`, Nexo conserva todas las clases y métodos. Para reducir una aplicación propia, revisá primero `unused`. Copiá únicamente los valores `name` de los candidatos que decidiste eliminar a una lista en la raíz del JSON. Los nombres son exactos y los métodos incluyen su descriptor JVM.

En la [configuración de ejemplo](examples/demo/shrink.json) se eliminan una clase aislada y un método privado de la demo.

```json
"shrink": ["com.demo.core.Obsoleto", "com.demo.core.BaseCalculo.anterior(I)I"]
```

Con la demo y la CLI compiladas, ejecutá desde la raíz del proyecto

```sh
./cli/build/install/nexo/bin/nexo unused --config examples/demo/shrink.json
./cli/build/install/nexo/bin/nexo inspect --config examples/demo/shrink.json
./cli/build/install/nexo/bin/nexo build --config examples/demo/shrink.json
java -Xverify:all -jar examples/demo/build/reduced/demo-obf.jar
```

Revisá las líneas `REMOVE` antes de construir. Si queda una referencia a un elemento seleccionado, la operación falla antes de publicar archivos. En un ciclo puede ser necesario revisar el grupo completo. `report.json` registra las eliminaciones en `removed`, su motivo y los tamaños totales en bytes. El mapa solo contiene miembros renombrados que permanecen en el JAR.

❓ La selección requiere conocer los consumidores externos y probar la aplicación. Conservá con `keep` los contratos dinámicos. Los recursos, campos individuales y métodos no privados quedan fuera de la selección.
