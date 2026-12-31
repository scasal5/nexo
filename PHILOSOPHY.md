# La identidad de un programa

Una aplicación puede calcular el mismo descuento después de cambiar el nombre de un método privado. Pero si otro componente busca ese método por su nombre, lo que parecía una elección interna se vuelve parte de un contrato.

En Nexo, la primera pregunta es qué espera el resto del sistema. La segunda es qué evidencia tenemos para sostenerlo.

Cada propuesta debe ser explicable. El mismo programa, con las mismas dependencias, configuración y herramientas, debería producir el mismo plan. Cuando falte información, la inspección debe mostrar esa incertidumbre.

La equivalencia funcional es un objetivo que requiere pruebas sobre casos concretos. Cuando una aplicación falla, el equipo necesita poder relacionar la traza con su código y distinguir lo que se pudo reconstruir de lo que se perdió.
