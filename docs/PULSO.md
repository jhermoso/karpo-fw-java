# Pulso de Karpo Java (framework)
Actualizado: 2026-12-07 · por: sesión de la aplicación · commit: 35b3f68
## Hecho últimamente
- 2026-12-07 · Dominio fusionado en `main`: `domain`, `vocab`, `spec` y `traits` portados a Java 25 con sus pruebas, cobertura de JaCoCo por encima del 80 % y mutación medida paquete a paquete · PR 2
- 2026-12-07 · Añadido el envoltorio de Maven (mvnw, Maven 3.9.16) para construir sin instalar nada · 06af52c
- 2026-12-07 · Instalada la forma de trabajo con roles, auditores y asesor, adaptada a Java · PR 1
- 2026-12-07 · Repositorio abierto: licencia, README y cuestionarios de la primera tarea · bbcfcde
## En curso
- Aplicación, sin aprobar: el constructor se paró tras la tarea 9 de 14 y no respondió más. Hay en la rama, ya en commits, cancelación y plazo en `Context`, `time`, `cache`, `domain.approval`, Jackson 3.2.4 con la forma JSON de todo el dominio, `log`, `trace`, `metrics`, `application` (puertos y tipos), `authz`, `authorization` y `events` (registro, bus e intermediario en memoria). Sin commit queda la tarea 10 (dobles de prueba en `testing`). Faltan outbox, orquestación, mensajería, hosting, aprobaciones, `pipeline` y el cierre con `docs/correspondencias.md` · carril/aplicacion
## Falta, por orden
1. Terminar la aplicación en la misma rama: tarea 10 (dobles de prueba), outbox y orquestación, mensajería, hosting y aprobaciones, `pipeline` y el cierre (`docs/correspondencias.md`, `README.md`, `BACKLOG.md` con las propuestas a `karpo-fw-go`), con las pruebas de varios hilos — depende de lo ya commiteado en la rama
2. Persistencia SQL, repositorios en memoria y su batería de conformidad — depende de la aplicación
3. Distribución (HTTP) y el resto — depende de la persistencia
4. Pasar a JUnit 6 y meter `THIRD-PARTY-NOTICES.md` en el jar — cuando el adaptador de PIT admita JUnit 6 y cuando se publique un artefacto (`BACKLOG.md`)
## Espera a Javier
- Decidir cómo se reanuda la construcción de la aplicación, que se paró sin aprobar, y revisar la PR cuando exista; fusionarla es cosa suya
- Revisar las desviaciones con Go del plan, sobre todo las que cambian el cable: lectura más estricta (campo obligatorio ausente, decimal con exponente o texto desconocido en un enum lanzan), la lectura pasa por el constructor y revalida, formas accidentales de Go que Java reproduce (`LanguageCode` y `TagSet` como `{}`, `Premises` con mayúscula, `{"LongID":n}`), y JSON igual por árbol y no por bytes
- Revisar las diferencias que afectan a operación: la clave y la huella de idempotencia no coinciden con las de Go, así que un almacén de idempotencia no se comparte entre un servicio Go y uno Java; los indicadores pasan de `go.*` a `jvm.*`; el log propio no usa `slog`; `Relay.run` vuelve con normalidad al cancelarse
- Decidir si se proponen a karpo-fw-go los cambios que Java ya aplica o necesita: `AuthorizationContext`, la clasificación de errores de las tres fronteras, los cierres de carrera de `MemoryCache.get` y `messaging.Recorder`, y los rechazos `"ES -MD"` y `http://[fe80::1%25ñ]/`; mientras Go no cambie, los dos frameworks discrepan
## Demo
- `.\mvnw.cmd -q verify` (con JAVA_HOME apuntando a un JDK 25) compila lo que hay en la rama y pasa sus pruebas con cobertura del 80 % por paquete; no se ha vuelto a ejecutar al escribir este pulso
- Todavía no hay outbox, orquestación, mensajería en proceso completa, `pipeline`, persistencia ni HTTP que ejecutar
