# Tarea «dominio»: los dos cuestionarios

Fecha: 2026-12-07. Contestados por Javier a la sesión de Theros que abrió el repositorio.

## Cuestionario 1, objetivos

1. **¿Dónde vive karpo-fw-java?** GitHub público.
2. **¿Qué alcance tiene la primera entrega del framework Java?** Dominio completo: esqueleto del
   proyecto + domain, vocab, spec y traits con sus pruebas portadas (unas 4.000 líneas de Go).
   Fija las convenciones (contexto, excepciones, genéricos) antes de tocar persistencia.
3. **¿Qué versión de Java y qué herramienta de construcción?** Java 25 + Maven.
4. **¿Qué dependencias externas admite el framework Java?** Mínimas: Jackson (JSON), HikariCP
   (pool de conexiones), drivers JDBC y JUnit en pruebas. Servidor HTTP del JDK con enrutador
   propio.

## Cuestionario 2, calidad exigida a los auditores

1. **Nivel general:** Estándar: los criterios de §5 de `FORMA-DE-TRABAJO.md` de Theros,
   trasladados a Java.
2. **Pruebas:** lo de §5 con JaCoCo y PIT: todas las pruebas de Go de esos cuatro paquetes
   portadas a JUnit, cobertura del 80 % y mutación con PIT paquete a paquete.
3. **Qué pesa más si hay que elegir:** corrección y rendimiento.
4. **Revisión específica (fidelidad):** mismo contrato, forma idiomática. Mismos nombres de
   concepto, mismas operaciones y misma semántica; la forma es Java (record, sealed, excepciones,
   Optional). Cada divergencia se anota en un documento de correspondencias Go↔Java.
