# Pulso de Karpo Java (framework)
Actualizado: 2026-12-08 · por: sesión de la aplicación · commit: 063e2f3
## Hecho últimamente
- 2026-12-08 · Capa de aplicación construida y aprobada: CQRS, contexto, puertos, autorización, `pipeline`, outbox, orquestación, mensajería, hosting, aprobaciones, eventos, tiempo, caché, `log`, `metrics` y `trace`, con Jackson 3.2.4 y la forma JSON de todo el dominio, las pruebas de Go portadas, pruebas con varios hilos y mutación medida · PR 3
- 2026-12-07 · Dominio fusionado en `main`: `domain`, `vocab`, `spec` y `traits` portados a Java 25 con sus pruebas, cobertura de JaCoCo por encima del 80 % y mutación medida paquete a paquete · PR 2
- 2026-12-07 · Añadido el envoltorio de Maven (mvnw, Maven 3.9.16) para construir sin instalar nada · 06af52c
- 2026-12-07 · Instalada la forma de trabajo con roles, auditores y asesor, adaptada a Java · PR 1
- 2026-12-07 · Repositorio abierto: licencia, README y cuestionarios de la primera tarea · bbcfcde
## En curso
- Aplicación: construida y aprobada, PR 3 abierta, a la espera de Javier · carril/aplicacion
## Falta, por orden
1. Repositorios en memoria, persistencia SQL y su batería de conformidad, con los tiempos de espera de JDBC y la interrupción de hilos que cuelgan de la cancelación de `Context` — depende de la aplicación fusionada
2. Distribución (HTTP) y el resto — depende de la persistencia
3. Pasar a JUnit 6 y meter `THIRD-PARTY-NOTICES.md` en el jar — cuando el adaptador de PIT admita JUnit 6 y cuando se publique un artefacto (`BACKLOG.md`)
## Espera a Javier
- Revisar y fusionar la PR 3 (aplicación)
- Saber que el constructor no usó subagentes (no tenía la herramienta): se apartó del reparto de modelos y esfuerzos del plan, sin efecto en el resultado; y que las tablas de símbolos de `docs/correspondencias.md` §2.7 a §2.14 van por paquete y no por tipo
- Revisar las divergencias con Go que cambian el cable: JSON igual por árbol y no por bytes, y un campo obligatorio ausente o un contenido inválido lanzan al leer (24, 46, 49); validación de `AuthorizationContext` y su nuevo nombre (35, C5); `Pipeline.validating` sólo convierte una `DomainException` (36); tipo de evento explícito, que afecta a Theros (C18, 23)
- Revisar las que afectan a operación: la idempotencia no se comparte con un servicio Go (25); los fallos agrupados salen como suprimidos y sin los prefijos de Go (26, C20); `Relay.run` vuelve con normalidad al cancelarse (28); el log propio no usa `slog` y los indicadores pasan de `go.*` a `jvm.*` (31 a 33)
- Divergencia 50 (nueva): un `Error` de Java cuenta como desenlace «error» en `Pipeline.observed` y `Relay.deliver`, y queda en el span, las métricas y el log; en Go un pánico no registra nada. Sólo cambia ante fallos de programación
- Divergencia 51 (nueva): desaparece la rama `Undetermined("invalid-snapshot")` de `DirectoryResolver.resolve`, que no se puede alcanzar ni en Java ni en Go; no cambia nada observable
- Decidir si `Context.retainedChildren()` se queda: es un método privado de paquete que sólo usan las pruebas para comprobar que `close()` suelta al hijo; no impide fusionar
- Decidir si se proponen a karpo-fw-go los cambios que Java ya aplica (`AuthorizationContext` validado, los cierres de carrera de `MemoryCache.get` y de `messaging.Recorder`, los rechazos `"ES -MD"` y `http://[fe80::1%25ñ]/` y fijar a propósito las formas JSON accidentales); mientras Go no cambie, los dos frameworks discrepan
## Demo
- `.\mvnw.cmd -q verify` (con JAVA_HOME apuntando a un JDK 25) compila la rama, pasa 806 pruebas sin fallos y cumple el 80 % de JaCoCo por paquete; comprobado de nuevo al cerrar la tarea
- Todavía no hay persistencia ni HTTP que ejecutar
