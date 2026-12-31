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
