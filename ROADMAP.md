# Hoja de ruta

## Hito 1 · Inspección

La primera entrega incluye configuración, inventario, consulta de firmas de plataforma y vista previa de métodos privados. Para aprobarla, ejecutar las pruebas con Gradle sobre JDK 21 en Linux y Windows. Comprobar referencias ausentes, diferencias entre Java 17 y 21, exclusiones y colisiones. Dos inspecciones de la demo deben producir el mismo plan y conservar el hash del JAR.

## Hito 2 · Transformación y mapa

Implementado en la CLI con renombrado privado y mapas por compilación. Verificar todas las clases, comparar el comportamiento de las demos y comprobar que la salida y el mapa sean reproducibles. Preservar el original ante fallos.

## Hito 3 · Diagnóstico

Implementado en `retrace`. La CI compara trazas reales antes y después de transformar la demo. Los tests cubren sobrecargas, ausencia de depuración, candidatos ambiguos, errores de formato y un JAR que no coincide con el mapa.

La publicación de la versión 0.1.0 requiere revisión del PR y una decisión de release independiente.
