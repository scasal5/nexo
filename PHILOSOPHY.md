# La identidad de un programa

Una aplicación puede calcular el mismo descuento después de cambiar el nombre de un método privado. Pero si otro componente busca ese método por su nombre, lo que parecía una elección interna se vuelve parte de un contrato.

En Nexo, la primera pregunta es qué espera el resto del sistema. La segunda es qué evidencia tenemos para sostenerlo.

Cada propuesta debe ser explicable. El mismo programa, con las mismas dependencias, configuración y herramientas, debería producir el mismo plan. Cuando falte información, la inspección debe mostrar esa incertidumbre.

La equivalencia funcional es un objetivo que requiere pruebas sobre casos concretos. Cuando una aplicación falla, el equipo necesita poder relacionar la traza con su código y distinguir lo que se pudo reconstruir de lo que se perdió.

## Lo que podemos afirmar

🧪 **Evidencia experimental.** Una prueba debe indicar qué entrada usó, qué observó y cómo repetirla.

🔒 **Contrato de diseño.** Cada compromiso debe indicar en qué condiciones se sostiene. Por ejemplo, una traza sin líneas puede conservar la identidad de un método si la clase y su nombre final lo identifican de manera única.

❓ **Pregunta abierta.** Cuando dos explicaciones siguen siendo posibles, mostramos las alternativas. La incertidumbre también ayuda a diagnosticar.

## Qué medimos

🔒 **Tamaño.** Medimos el archivo que recibe el usuario. Una clase que parece sobrar es una pregunta para quien mantiene la aplicación. El ahorro se calcula sobre el resultado real.

🔒 **Representación.** Un cambio de nombre puede mantenerse en el JAR. La disposición de una vista decompilada depende de la herramienta que la presenta.

🧪 **Comportamiento.** La [prueba de la demo](https://github.com/scasal5/nexo/actions/runs/53027584347) compara resultados y reconstruye una excepción. Esa evidencia cubre los casos ejecutados.

❓ **Alcance.** ¿Qué ocurre si un complemento externo invoca un método por su nombre? El análisis estático puede desconocer ese contrato. Antes de eliminar algo tenemos que poder explicar por qué se considera prescindible y qué quedó fuera del análisis.

[Hoja de ruta](ROADMAP.md) · [Decisiones de ingeniería](ARCHITECTURE.md)
