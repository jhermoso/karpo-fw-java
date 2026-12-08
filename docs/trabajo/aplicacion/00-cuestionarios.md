# Tarea «aplicación»: los dos cuestionarios

Fecha: 2026-12-07. Contestados por Javier a la sesión de Theros que encargó la tarea. Cada línea
es la pregunta y, entre comillas, la opción que eligió, con lo que esa opción decía.

## Cuestionario 1, objetivos

1. **Alcance:** «Aplicación entera (Recomendado)»: todo `pkg/application` (CQRS, contexto,
   puertos, authz, authorization, pipeline, outbox, orchestration, messaging, hosting) más
   events, time, cache y messaging en proceso.
2. **Aprobaciones:** «Sí, las dos (Recomendado)»: se portan `domain/approval` y
   `application/approval`; se cierra lo pendiente del dominio.
3. **Observación:** «Los tres paquetes enteros»: se portan ahora log, metrics y trace completos.
4. **Decisiones del 2026-12-07:** «Sí, todas (Recomendado)»: Java 25 con Maven, dependencias
   mínimas, mismo contrato en forma idiomática, referencia karpo-fw-go v0.5.0.

## Cuestionario 2, calidad exigida a los auditores

1. **Nivel:** «Estándar (Recomendado)»: los criterios de §5 tal cual, como en el dominio.
2. **Pruebas:** «Además, concurrencia»: las pruebas de Go portadas, cobertura JaCoCo del 80 % y
   mutación con PIT, más pruebas con varios hilos del bus, el broker, la caché, el outbox y la
   idempotencia.
3. **Prioridades:** «Corrección, Seguridad con hilos»: mismo comportamiento que karpo-fw-go con
   las divergencias en `docs/correspondencias.md`; contratos de concurrencia explícitos y
   probados en lo que se comparte entre hilos.

## Notas de la sesión que encargó la tarea (no son respuestas de Javier)

- Tamaños en v0.5.0, sin pruebas: application ≈ 2.860 líneas; events 165; time 109; cache 121;
  messaging 67; log 230; metrics 515; trace 507.
- `pkg/application` importa en sus pruebas `persistence/memory`, `testing/testkit` y
  `testing/repotest`, que no entran en el alcance: el analista decide qué dobles de prueba hacen
  falta y lo anota. Los repositorios en memoria son la entrega siguiente.
- `BACKLOG.md` apunta «Cancelación y plazo en Context»: outbox, orchestration y hosting
  probablemente lo necesiten; el analista dice si entra aquí.
- Cualquier dependencia fuera de las ya decididas (Jackson, HikariCP, controladores JDBC, JUnit,
  JaCoCo, PIT) es decisión de Javier: se para y se pregunta, no se añade.

## Objetivos (respuestas de Javier)

1. Alcance = «Aplicación entera (Recomendado)»: todo pkg/application (CQRS, contexto, puertos, authz, authorization, pipeline, outbox, orchestration, messaging, hosting) más events, time, cache y messaging en proceso.
2. Aprobaciones = «Sí, las dos (Recomendado)»: se portan domain/approval y application/approval; se cierra lo pendiente del dominio.
3. Observación = «Los tres paquetes enteros»: se portan ahora log, metrics y trace completos.
4. Decisiones del 2026-12-07 = «Sí, todas (Recomendado)»: Java 25 con Maven, dependencias mínimas, mismo contrato en forma idiomática, referencia karpo-fw-go v0.5.0.

## Calidad exigida (respuestas de Javier)

1. Nivel = «Estándar (Recomendado)»: los criterios de §5 tal cual, como en el dominio.
2. Pruebas = «Además, concurrencia»: las pruebas de Go portadas, cobertura JaCoCo del 80 % y mutación con PIT, más pruebas con varios hilos del bus, el broker, la caché, el outbox y la idempotencia.
3. Prioridades = «Corrección, Seguridad con hilos»: mismo comportamiento que karpo-fw-go con las divergencias en docs/correspondencias.md; contratos de concurrencia explícitos y probados en lo que se comparte entre hilos.

## Decisiones de Javier durante la tarea (2026-12-07)

Preguntadas por la sesión que lanzó el arnés, al pararse el plan:

1. **Línea de Jackson:** «Jackson 3.2.4 (Recomendado)» (`tools.jackson`, con `jackson-annotations` 2.x).
2. **JSON de `Money`, `ValidPeriod`, `Actor`, `AuditRecord` y los otros once tipos del dominio:**
   «Traerlos ahora». No se aplaza: C8 se cumple entera en esta tarea.
3. **Cambios de convención (C5, C18, C20):** «No, parar y revisar». Criterio que dio: las mismas
   convenciones en todos los lenguajes; un cambio para uno solo necesita un argumento que lo
   justifique, o hay que plantearse cuál es el error de la convención. Pidió comparar con la
   versión de C# (`Karpo.fw.cs`). Para el tipo de evento (C18): nombre explícito.

### Cierre de las tres convenciones (sesión, con el criterio de Javier)

Comparado con `Karpo.fw.cs` (`main`, commit `1882ad1`) y con `karpo-fw-go` v0.5.0:

- **C5, nombres.** `authz.Context` → `AuthorizationContext`. C# ya lo llama `AuthorizationContext`
  y el comentario de Go lo nombra así («AuthorizationContext del contrato v1»): dos de tres. Queda
  propuesto a `karpo-fw-go` en `BACKLOG.md`. `DirectoryResolver` y `VanillaTracer` no tienen
  equivalente en C# (allí sólo hay la interfaz del resolutor y no hay trazador propio): son
  renombres sólo de Java, justificados porque Java no tiene alias de importación y los dos nombres
  coinciden en un mismo fichero del framework.
- **C18, tipo de evento.** Nombre explícito (decisión de Javier): constante `TYPE` y registro con
  nombre y clase. C# no sirve de referencia: usa el nombre de la clase (`GetType().Name`) y un
  registro por reflexión, y su `EventType` no admite el punto de `approval.requested`.
- **C20, envolturas.** Se mantiene lo del plan. Donde C# tiene equivalente coincide con él: el
  desenlace se clasifica por el tipo exterior, sin recorrer causas, y de varios fallos manda el
  primero. Las tres fronteras que envuelven no existen en C#; ahí se sigue a Go, que también
  envuelve. La única diferencia con Go es que el desenlace de una frontera envuelta es `error` y no
  el de su causa; argumento: la orden ya se confirmó, y contar como «conflicto» un fallo de
  publicación posterior al commit es engañoso. Se propone a `karpo-fw-go` en `BACKLOG.md`. La frase
  de §1.1 «las excepciones de dominio no se envuelven» se precisa: no se envuelven para añadir
  contexto; sólo donde la frontera cambia el significado del fallo.

## Objetivos (respuestas de Javier)

1. Alcance = «Aplicación entera (Recomendado)»: todo pkg/application (CQRS, contexto, puertos, authz, authorization, pipeline, outbox, orchestration, messaging, hosting) más events, time, cache y messaging en proceso.
2. Aprobaciones = «Sí, las dos (Recomendado)»: se portan domain/approval y application/approval; se cierra lo pendiente del dominio.
3. Observación = «Los tres paquetes enteros»: se portan ahora log, metrics y trace completos.
4. Decisiones del 2026-12-07 = «Sí, todas (Recomendado)»: Java 25 con Maven, dependencias mínimas, mismo contrato en forma idiomática, referencia karpo-fw-go v0.5.0.

Decisiones de Javier durante la tarea (2026-12-07), al pararse el plan anterior; están también en docs/trabajo/aplicacion/00-cuestionarios.md y NO se vuelven a preguntar:

5. Línea de Jackson = «Jackson 3.2.4 (Recomendado)» (tools.jackson, con jackson-annotations 2.x). Decidido.
6. JSON de Money, ValidPeriod, Actor, AuditRecord y los otros once tipos del dominio = «Traerlos ahora». No se aplaza nada: cada tipo con forma JSON en Go tiene su regla en el códec y su dorado generado con Go en esta tarea. Desaparece la parte (iii) «Aplazados» de la divergencia 24 y la línea de BACKLOG.md; AuditRecord se serializa.
7. Convenciones = «No, parar y revisar», con este criterio: las mismas convenciones en todos los lenguajes; un cambio para uno solo necesita un argumento que lo justifique, o hay que plantearse cuál es el error de la convención. Tras comparar con Karpo.fw.cs (C#), la sesión las cierra así, con su porqué escrito en 00-cuestionarios.md, que debe pasar a docs/correspondencias.md: C5 authz.Context → AuthorizationContext (C# ya lo llama así; se propone a karpo-fw-go en BACKLOG.md); DirectoryResolver y VanillaTracer son renombres sólo de Java, justificados por la falta de alias de importación; C18 nombre de evento explícito (constante TYPE, registro con nombre y Class<E>), decidido por Javier; C20 se mantiene (tres fronteras envuelven como en Go; el desenlace se clasifica por el tipo exterior y de varios fallos manda el primero, como en C#), precisando la frase de §1.1 y proponiendo a karpo-fw-go la diferencia de clasificación.

## Calidad exigida (respuestas de Javier)

1. Nivel = «Estándar (Recomendado)»: los criterios de §5 tal cual, como en el dominio.
2. Pruebas = «Además, concurrencia»: las pruebas de Go portadas, cobertura JaCoCo del 80 % y mutación con PIT, más pruebas con varios hilos del bus, el broker, la caché, el outbox y la idempotencia.
3. Prioridades = «Corrección, Seguridad con hilos»: mismo comportamiento que karpo-fw-go con las divergencias en docs/correspondencias.md; contratos de concurrencia explícitos y probados en lo que se comparte entre hilos.
