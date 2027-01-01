# Arquitectura de la inspección

1. La CLI valida la configuración y lee el punto de entrada del manifiesto.
2. El módulo bytecode usa ASM para inventariar clases, firmas, jerarquías y referencias en instrucciones. Solo procesa datos del JAR.
3. GlobalIndex combina entrada y dependencias declaradas. PlatformIndex busca firmas de Java 17 en el archivo ct.sym de un JDK 21 completo y las de Java 21 en los paquetes exportados de la imagen jrt. Si faltan las firmas de Java 17, la inspección falla explícitamente.
4. El planificador recorre las superclases e interfaces y reserva los nombres existentes. Excluye constructores, miembros sintéticos, métodos nativos y callbacks conocidos de serialización. Las propuestas se asignan en orden estable por clase y firma.
5. La CLI imprime el plan y conserva el JAR original. Un código 0 indica que terminó la inspección y puede incluir advertencias.

## Límites

El análisis busca referencias simbólicas por propietario, nombre y descriptor. No reproduce todas las reglas de acceso y enlace de la JVM. Las llamadas polimórficas por firma y los tipos internos de módulos pueden generar falsos positivos. Los nombres generados en ejecución, anotaciones, metadatos genéricos, reflexión y serialización personalizada requieren revisión adicional. Solo se admite el formato de JAR convencional. No se inspeccionan recursivamente archivos anidados.

El índice conserva símbolos y referencias en memoria. El procesamiento es secuencial hasta disponer de mediciones de rendimiento.

## Transformación

El plan conserva el propietario, nombre y descriptor originales de cada miembro. ASM aplica esas claves a todas las clases, incluidos los llamadores excluidos del renombrado. Las clases de entrada nunca se cargan en la JVM para verificarlas. CheckClassAdapter examina su estructura y BasicVerifier analiza los métodos con código. Una segunda inspección comprueba las referencias estáticas del resultado. Estas comprobaciones no demuestran equivalencia funcional ni sustituyen las pruebas de la aplicación.

Se conservan los campos de clases serializables y records, los callbacks de serialización, los miembros sintéticos y los destinos referenciados desde clases con deserialización de lambdas. Esta última regla puede conservar más símbolos de los necesarios. Los campos privados de otras clases requieren activación explícita.

El manifiesto se escribe primero, el resto de las entradas en orden estable y con fecha fija. El mapa ordenado incluye los hashes SHA-256 de entrada y salida. El directorio temporal se mueve al destino solo después de validar la salida. No se reemplazan directorios existentes.

## Diagnóstico

🔒 **Contrato de diseño.** Los comandos comparten el esquema 1 de mapping.json. El índice inverso usa clase y nombre final de método. Los campos quedan fuera del índice. Se preservan los prefijos de módulo y cargador, las líneas desconocidas, los mensajes de excepción y los finales de línea. Ante más de un candidato se mantiene la trama original y se listan las firmas ordenadas.

🧪 **Pruebas reproducibles.** Ejecutá `./gradlew :cli:test --tests nexo.cli.RetraceTest` en JDK 21. La prueba compila dos sobrecargas con y sin información de depuración, genera un JAR transformado, fuerza una excepción y compara la traza reconstruida con la original. El workflow también prueba la distribución instalada.

❓ **Límites.** El hash compara el archivo proporcionado con el valor guardado en el mapa. No autentica el origen del mapa ni prueba qué binario produjo una traza aislada. Se admiten tramas estándar de Java en texto UTF-8. Los formatos de logging con prefijos personalizados, el inlining y la recuperación de líneas eliminadas quedan fuera de alcance. Se leen el mapa y la traza completos en memoria.

## Opciones por clase

El conjunto de clases sigue las reglas include y keep y excluye el punto de entrada declarado en el manifiesto. La política de nombres usa letras visibles, sin controles bidireccionales. Los nombres locales se asignan por método y los parámetros se asocian a sus slots JVM, contando dos para long y double. El mapa de retrace sigue describiendo miembros.

Las cargas ICONST, BIPUSH, SIPUSH y LDC de tipo Integer se expanden con aritmética de 32 bits. ASM recalcula la profundidad máxima de pila. La vista compacta lee clases del JAR indicado, sin resolver rutas de archivos del usuario. Procesa los tokens de CFR para conservar espacios dentro de los literales. No es una exportación de fuentes recompilables.

## Contratos de evolución

🔒 El índice conserva referencias por clase y destinos de llamadas por método. El planificador reserva nombres y aplica reglas keep por clase o paquete. Un índice de referencias no demuestra qué métodos se ejecutan. El análisis de uso queda separado del plan de transformación.

🧪 [CompactTest](cli/src/test/java/nexo/cli/CompactTest.java) contrasta los nombres guardados en la clase, la salida de CFR y el resultado de ejecutar una muestra controlada. La [CI de referencia](https://github.com/scasal5/nexo/actions/runs/53027584347) ejercitó este flujo.

❓ Sigue abierta la cobertura de contratos dinámicos para una futura eliminación opcional. Los límites y criterios de aceptación se mantienen en la [hoja de ruta](ROADMAP.md).

## Análisis de uso · 0.2.0

🔒 [UsageAnalyzer](core/src/main/java/nexo/core/usage/UsageAnalyzer.java) usa el índice de la entrada y las dependencias. Recorre las referencias de clase desde el manifiesto, otros métodos main convencionales, clases públicas, clases excluidas, tipos referenciados por dependencias, servicios y proveedores declarados en la entrada. También conserva clases con anotaciones detectadas en declaraciones y tipos mencionados por nombre literal. Las referencias de todos los métodos de una clase alcanzada cuentan, incluso las de métodos sin llamadas conocidas.

Para métodos privados reutiliza las exclusiones del planificador con una política independiente de los interruptores de renombrado. Excluye clases protegidas, métodos mencionados por nombre literal y destinos alcanzables desde métodos conservados. Evita repetir métodos de clases candidatas. El recorrido de clases y la búsqueda de referencias a métodos son análisis distintos.

🔒 Un manifiesto sin Main-Class válida en el índice, referencias no resueltas o ciertas consultas dinámicas suspenden los candidatos en todo el informe. Se revisan Class.forName, ClassLoader.loadClass, Class.getMethod y Class.getDeclaredMethod. Solo se reconoce como indicio literal una cadena cargada inmediatamente antes de la llamada. Sobrecargas con varios argumentos pueden provocar advertencias conservadoras.

❓ No hay análisis completo de flujo de datos, anotaciones de tipo, configuración externa ni bibliotecas de reflexión. La lista de candidatos puede contener ciclos. El informe por sí solo no autoriza eliminaciones.

Para repetir los casos de prueba con JDK 21 ejecutá `./gradlew :cli:test --tests nexo.cli.UnusedTest`.

## Selección y reducción · 0.2.1

🔒 Cada método se identifica por propietario, nombre y descriptor. Se registran llamadas y destinos de handles, incluidos los usados por invokedynamic. Todos los métodos que no sean candidatos privados inician el recorrido. Esto conserva las implementaciones virtuales sin intentar predecir qué receptor elegirá la JVM. Los ciclos de métodos privados sin ruta desde esas raíces quedan disponibles para revisión.

`unused` propone. `inspect` y `build` validan la selección explícita contra el índice de la entrada actual. Si hay advertencias o elementos ajenos a los candidatos, se rechaza la solicitud. [RemovalCheck](bytecode/src/main/java/nexo/bytecode/RemovalCheck.java) recorre con ASM lo que quedaría tras aplicar solo esa selección. Comprueba referencias simbólicas, firmas genéricas y metadatos estándar que ASM remapea. Tras escribir en el directorio temporal, se vuelve a inspeccionar el resultado y se compara el número de clases con el esperado.

❓ No se interpreta el contenido de recursos arbitrarios ni se modelan todos los mecanismos de carga dinámica. La opción se limita a aplicaciones con entrada declarada. La comprobación estructural se complementa con pruebas de ejecución sobre muestras controladas.
