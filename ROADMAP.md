# Hoja de ruta

## Hito 1 · Inspección

La primera entrega incluye configuración, inventario, consulta de firmas de plataforma y vista previa de métodos privados. Para aprobarla, ejecutar las pruebas con Gradle sobre JDK 21 en Linux y Windows. Comprobar referencias ausentes, diferencias entre Java 17 y 21, exclusiones y colisiones. Dos inspecciones de la demo deben producir el mismo plan y conservar el hash del JAR.

## Hito 2 · Transformación y mapa

Pendiente. Validar primero los contratos de serialización y la resolución de referencias. Verificar todas las clases, comparar el comportamiento de las demos y comprobar que la salida y el mapa sean reproducibles. Preservar el original ante fallos.

## Hito 3 · Diagnóstico

Pendiente. Reconstruir nombres con el mapa del build correspondiente. Reportar líneas solo si están disponibles y marcar ambigüedades. Probar tanto con información de depuración como sin ella.
