# Hoja de ruta de Nexo

[Principios y leyenda](PHILOSOPHY.md) · [Arquitectura](ARCHITECTURE.md) · [Uso](README.md)

🔒 Cada versión equilibra tres objetivos. Reducir el JAR, transformar su representación y preservar el comportamiento que espera quien usa la aplicación. Medimos los costos desde la primera versión. Los números de versión organizan el trabajo y la publicación de cada release se decide por separado.

🧪 identifica resultados observados en pruebas concretas, 🔒 requisitos de diseño y ❓ preguntas pendientes. Un cambio de etapa requiere pruebas reproducibles y límites documentados.

## v0.1.0 · Motor base

🧪 Los [hitos de inspección](https://github.com/scasal5/nexo/pull/1), [transformación](https://github.com/scasal5/nexo/pull/2) y [diagnóstico](https://github.com/scasal5/nexo/pull/3) están integrados, junto con la [validación de enteros](https://github.com/scasal5/nexo/pull/4). La demo comprueba dos builds idénticos, la integridad de la entrada, el comportamiento y la reconstrucción de una excepción. El mapa permite comprobar el hash del JAR. Su origen requiere confianza independiente.

🔒 Mantener estas pruebas en Linux y Windows. Registrar clases, miembros renombrados y bytes de entrada y salida en report.json. La reflexión y la serialización personalizada requieren contratos explícitos.

## v0.1.1 · Nombres y vista previa

🧪 [PR #5](https://github.com/scasal5/nexo/pull/5) integrado. La [CI](https://github.com/scasal5/nexo/actions/runs/53027584347) ejercitó identificadores chinos y árabes, parámetros, variables locales y expresiones enteras. La vista en una línea pertenece a preview.

🔒 Verificar los cambios de bytecode y la ejecución además de la salida de CFR. Vigilar el tamaño de los métodos y la compatibilidad de los nombres consultados por reflexión.

## v0.2.0 · Análisis sin eliminación

🔒 Sobre el inventario de v0.1, informar candidatos por clase y método privado con su motivo. Separar los recursos que requieren revisión. Conservar las raíces declaradas, los proveedores de servicios y las referencias conocidas por literales. Ante referencias sin resolver, explicar la incertidumbre y suspender las propuestas.

🔒 Probar ciclos aislados, llamadas transitivas, exclusiones, reflexión, servicios, ausencia de punto de entrada y dos informes idénticos sin cambios en el JAR. Medir bytes de entrada y contar candidatos por categoría. Los candidatos no equivalen a un ahorro confirmado.

❓ Queda por evaluar la cobertura en aplicaciones que cargan clases por configuración externa.

🧪 La [CI de v0.2.0](https://github.com/scasal5/nexo/actions/runs/53040965415) ejecutó el análisis en Linux y Windows.

## v0.2.1 · Eliminación opcional

🔒 La opción shrink enumera clases y métodos privados por nombre exacto. Los métodos de despacho virtual son raíces del análisis. Se rechazan selecciones con advertencias, símbolos protegidos o referencias residuales. Los recursos se conservan hasta contar con reglas específicas y pruebas.

🧪 La [primera corrida](https://github.com/scasal5/nexo/actions/runs/53062006988) comparó dos builds reducidos de la demo, su salida y sus trazas. [ShrinkTest](cli/src/test/java/nexo/cli/ShrinkTest.java) ejecutó una aplicación de prueba con Apache Commons CSV 1.9.0 incluido en el JAR, reflexión y servicios. Las clases de la dependencia se mantuvieron fuera de la selección.

❓ Falta validar la reducción del propio código de una aplicación externa antes de generalizar resultados o publicar una versión estable.

🔒 Registrar cada eliminación, su motivo y los bytes reales antes y después. Exigir equivalencia en la demo y un proyecto externo, incluyendo recursos, servicios y reflexión. Mantener el mapa y la salida reproducibles.

## v0.3.0 · Clases, paquetes y miembros compatibles

🔒 Aplicar después de la reducción. Extender keep, hoy por clase y paquete, a miembros individuales. Preservar por defecto las API externas. Probar con un consumidor compilado por separado, herencia, servicios, recursos relativos y reflexión. Actualizar el mapa de retrace y verificar trazas con clases renombradas. Contar cambios y exclusiones por categoría.

❓ La ausencia de referencias internas no permite deducir que una API pública carece de usuarios externos.

## v0.4.0 · Tamaño y rendimiento

🔒 Comparar v0.2 y v0.3 con las mediciones de referencia. Separar costo de ejecutar Nexo y costo de ejecutar la aplicación. Registrar tamaño, tiempo, arranque y memoria máxima en varias corridas con entorno documentado. Comprobar resultados, excepciones y orden de inicialización antes de aceptar optimizaciones.

❓ Medir cuánto aporta la compresión adicional sobre el JAR ya reducido.

## v0.5.0 · Evaluación independiente

🔒 Comparar las mismas muestras originales y transformadas con versiones fijadas de CFR, Vineflower y Procyon. Registrar por herramienta si produce fuentes y si recompilan. Separar la prueba visual de la verificación ASM y de la ejecución en la JVM.

❓ La recompilación por sí sola no mide la comprensión humana.

## v0.6.0 · Perfiles

🔒 Cuando existan mediciones de las etapas anteriores, definir Size, Balanced y Protection como configuraciones explícitas validadas por el mismo parser. Ejecutar la matriz de CI y publicar las métricas por perfil. Todos respetan keep, determinismo y validaciones.

## v1.0 · Estabilidad

🔒 Tras un ciclo de releases sin regresiones, versionar los contratos de configuración y mapa. Probar lectura de mapas anteriores y documentar migraciones. Mantener la leyenda en los cuatro documentos. Publicar entradas, versiones, comandos, resultados y tolerancias por entorno para reproducir las mediciones sin infraestructura privada.

❓ Seleccionar un proyecto público de referencia con versión y licencia documentadas antes de publicar comparaciones.
