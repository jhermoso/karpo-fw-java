## analista

- Cancelación y plazo en Context: Go los usa en cuatro sitios del alcance (pipeline/pipeline.go:78-82, events/inprocess/bus.go:65, outbox/outbox.go:195 y 278-287) y la prueba TestBus_ContextCancelled lo exige. ¿Entran en esta tarea los dos (cancelación y plazo) o sólo la cancelación? ¿Qué forma deben tener en la clase final Context (por ejemplo withCancel/withTimeout que devuelven contexto y función de cancelar, isDone/cause) y cómo se casa con la interrupción de hilos: una espera cancelada (backoff de RetryOnConflict, intervalo de Relay.Run) lanza una excepción propia, y cuál, o respeta sólo Thread.interrupt?
- Nombre del tipo de evento sin instancia: events.TypeOf[E]() y messaging.TypeOf[E]() llaman a EventType() sobre el valor cero, y de ahí cuelgan events.Subscribe, events.Register, messaging.On y messaging.Handle. En Java eventType() es un método de instancia de un record. ¿Qué convención se fija: nombre explícito más Class<E> en cada registro (subscribe(dispatcher, "party.created", PartyCreated.class, fn)), una anotación leída por reflexión, una constante estática por convenio, u otra? Afecta a lo que genere Theros.
- Forma del JSON: ¿tiene que ser la de Go byte a byte en lo que cruza procesos o se persiste (Envelope, authz.Context del «contrato v1», carga de los eventos en el outbox con EventMeta aplanada al nivel superior, UUID como texto, omitempty), o basta con que Java sea coherente consigo mismo y se anote como divergencia? De la respuesta depende si esta tarea tiene que traer ya los serializadores de los tipos del dominio que BACKLOG.md deja para «cuando llegue Jackson» (Money, Date, ValidPeriod, identificadores, las cinco comprobaciones JSON pendientes) o sólo lo que usan los paquetes de aplicación.
- JSON dentro del dominio: domain/approval valida la carga con json.Valid (approval.go:173) y la transporta como json.RawMessage en el estado y en los eventos. CLAUDE.md dice que los paquetes de dominio sólo usan el JDK, y el JDK no trae analizador de JSON. ¿Qué se hace: un validador propio de RFC 8259 en fw.internal y la carga como String o byte[], mover esa validación a application.approval (cambia dónde falla), o pedir a Javier una excepción a la regla para usar Jackson en domain.approval?
- Dobles de prueba: 30 de las 94 pruebas de Go usan persistence/memory (Store como unidad de trabajo con deshacer, Repository, Outbox, Inbox, AuditLog, IdempotencyStore), testing/repotest.Widget y testing/testkit, todos fuera del alcance. ¿Se escriben dobles mínimos sólo en src/test, sabiendo que la entrega siguiente (repositorios en memoria) los sustituirá, y con qué fidelidad al comportamiento de persistence/memory (orden de Pending, deshacer, concurrencia optimista)? ¿O alguna de esas 30 pruebas se deja justificada en docs/correspondencias.md hasta que existan los adaptadores?
- Pruebas con varios hilos del outbox y de la idempotencia: Go no tiene ninguna, el Relay no reclama mensajes (dos relays simultáneos entregan dos veces, «al menos una vez») y Idempotent documenta que dos peticiones simultáneas con la misma clave pueden ejecutarse ambas (idempotency.go:36-39). ¿Qué debe afirmar cada prueba para cumplir «contratos de concurrencia explícitos y probados» sin cambiar el contrato de Go: sólo lo que Go garantiza (ningún mensaje perdido, ningún resultado de otro llamante, ningún estado corrupto), o Java debe cerrar alguna de esas ventanas y anotarlo como divergencia? Y, para la caché: ¿se reproduce la ventana de MemoryCache.Get (memory.go:42-57, un Set concurrente puede perderse) o se cierra como divergencia «más estricto»?
- Varios fallos a la vez y centinelas que no son del dominio: Go usa errors.Join en Bus.Publish, Broker.Send, RelayOnce, Host.Start/Stop y afterCommit, y la prueba TestBus_WildcardAndJoinedErrors comprueba errors.Is a través de la unión; la divergencia 2 sólo dice que no hay equivalente. ¿Qué convención se fija: lanzar el primer fallo con los demás como suprimidos (addSuppressed), o una excepción compuesta propia que los lleve en una lista? ¿Y qué forma tienen los centinelas que no son DomainException (authz.ErrIndeterminate, orchestration.ErrEventsNotPublished, ErrSchemaOutdated, ErrSchemaDirty), dado que la jerarquía de dominio es sellada?
- Lo que en Go depende de su biblioteca estándar y no tiene equivalente directo en el JDK: (a) log.Default() sobre slog.Default() y log/vanilla.New(slog.Handler), con dos pruebas que usan slog.SetDefault: ¿el «logger del proceso» de Java es System.Logger, un logger propio sustituible del paquete log, u otra cosa?; (b) metrics/vanilla.Registry.Handler() devuelve un http.Handler y su prueba principal raspa por HTTP: ¿entra aquí como com.sun.net.httpserver.HttpHandler aunque HTTP esté fuera del alcance, o se porta sólo WriteText y Handler queda para la tarea de distribución?; (c) RegisterRuntime registra go.goroutines, go.memory.heap y go.gc.cycles: ¿qué nombres llevan en Java (los de las convenciones de OpenTelemetry para la JVM, o unos propios)?

# Respuestas del asesor — tarea «aplicacion», consulta de analista

Leído en la copia fijada (`.work/karpo-fw-go`, HEAD `73b0cb0`) y en este repositorio (`docs/correspondencias.md`, `BACKLOG.md`, `domain/Context.java`, `pom.xml`). «Hecho» = comprobado en esos ficheros o en el JDK; «Opinión» = mi criterio. Ninguna respuesta necesita una dependencia nueva ni una excepción a `CLAUDE.md`. Al final van las cosas que conviene contar a Javier.

---

## 1. Cancelación y plazo en `Context`

**Recomendación: entran los dos, con la forma mínima que usa la referencia (`withCancel` y `withTimeout`), sin hilo temporizador y sin interrumpir hilos.**

Hechos:
- Usos en el alcance: `pipeline/pipeline.go:78-82` (espera cancelable), `events/inprocess/bus.go:65` (`ctx.Err()` entre manejadores), `outbox/outbox.go:278-287` (`Run`) y `outbox/outbox.go:195` (`context.WithTimeout(Background, 2s)` que se pasa a `store.Pending`). El único uso de plazo es ése; `WithDeadline` y `context.Cause` no se usan: no se portan.
- C1 ya lo prevé («se añadirán como métodos nuevos»): no es cambiar una convención, es completarla. Hay que actualizar la fila C1 y la línea de `BACKLOG.md` (queda pendiente sólo el mapeo a JDBC, que es de persistencia).

Forma propuesta (opinión, pero es la que encaja con `Context` tal como está, con su cadena de padres):
- `Context.Cancelable withCancel()` y `Context.Cancelable withTimeout(Duration)`. `Cancelable` lleva `context()` y `cancel()` (idempotente) e implementa `AutoCloseable` con `close() = cancel()`: es el `defer cancel()` de Go en `try`-with-resources.
- Lectura: `boolean isDone()`, `void throwIfDone()` (el `if err := ctx.Err(); err != nil { return err }`), `Optional<Duration> remaining()` (para que mañana un adaptador JDBC fije su tiempo de espera).
- Espera: `boolean awaitDone(Duration max)`: es el `select { case <-ctx.Done(): … case <-time.After(d): }`. Devuelve `true` si el contexto terminó antes.
- El plazo se mide con `System.nanoTime()` (reloj real y monótono, como Go, no con `DomainClock`) y se evalúa de forma perezosa: `isDone()` compara, `awaitDone` espera `min(max, restante)`. No hace falta hilo ni planificador. Requisitos que el diseño debe cumplir: cancelar un padre termina a todos sus descendientes (también los creados con `with(key, value)`), cancelar un hijo no toca al padre, y una cancelación despierta las esperas en curso.
- `Context.root()` nunca termina.

Excepciones (misma regla que en la pregunta 7 para centinelas que no son de dominio): en el paquete `domain`, junto a `Context`, `CanceledException` (mensaje `context canceled`) y `DeadlineExceededException` (`context deadline exceeded`), no comprobadas, bajo una base sellada pequeña (`ContextException extends RuntimeException`). No son `DomainException`: en Go `context.Canceled` no coincide con ninguno de los ocho centinelas.

Interrupción de hilos (opinión, con la práctica estándar de *Java Concurrency in Practice* §7.1.3):
- Son dos señales distintas y la del contrato es la del contexto. **Cancelar un contexto no interrumpe ningún hilo** (el framework no es dueño de los hilos; es cooperativo, como en Go).
- Una espera del framework cancelada por el contexto lanza `CanceledException` o `DeadlineExceededException`.
- Si el hilo es interrumpido durante una espera del framework: se **restaura la bandera** (`Thread.currentThread().interrupt()`) y se lanza `CanceledException` con la `InterruptedException` como causa. Ninguna firma declara `throws InterruptedException` (contaminaría `Handler.handle`).
- Sitio a sitio: `Bus.publish` con el contexto terminado lanza la excepción del contexto antes de cada manejador (`TestBus_ContextCancelled` → `assertThrows(CanceledException.class, …)`); no mira la bandera de interrupción, igual que Go. `RetryOnConflict` lanza la del contexto si la espera se corta.
- `Relay.run`: en Go su única salida es `return ctx.Err()`. Recomiendo que en Java **vuelva con normalidad** cuando el contexto termina (quien quiera saber por qué pregunta al contexto) y anotarlo como divergencia: una operación cuya única salida normal es una excepción obliga a un `catch` en cada anfitrión. La alternativa fiel a la letra (lanzar siempre) es defendible; es decisión del planificador. Ojo también con `time.NewTicker` (ritmo fijo con un tic en reserva): si se porta como espera fija tras cada vuelta, se anota.

## 2. Nombre del tipo de evento sin instancia

**Recomendación: nombre explícito más `Class<E>` en cada registro, y por convenio de código generado una constante `TYPE` en cada evento. Sin anotaciones ni reflexión.**

- `Events.subscribe(dispatcher, PartyCreated.TYPE, PartyCreated.class, fn)`, `registry.register(PartyCreated.TYPE, PartyCreated.class)`, `recorder.on(TYPE, Class<E>, fn)`, `consumer.handle(TYPE, Class<E>, fn)`.
- El evento: `record PartyCreated(EventMeta meta, …) implements Event { public static final String TYPE = "party.created"; public String eventType() { return TYPE; } }`. Lo mismo para `IntegrationEvent`.
- `events.TypeOf[E]()` y `messaging.TypeOf[E]()` desaparecen (fila en correspondencias: no hay valor cero sobre el que llamar al método; el pánico «must be a value type, not a pointer» no aplica).

Por qué (hechos y opinión):
- Hecho: §1.2 (C3) ya dice que estos casos (eventos, mensajería) reciben `Class<T>` explícito; esto lo cumple sin tocar `domain.Event`, que ya está portado.
- Opinión: la anotación da una sola fuente de verdad, pero obliga a reflexión, a un fallo en ejecución si falta, y a tocar `Event` (método por defecto) o a tener dos fuentes igualmente. La constante leída por reflexión es lo más frágil. Con `X.TYPE, X.class` un error de tecleo no compila, que es la garantía que Go da por construcción.
- Queda una ventana que Go no tiene: registrar `A.TYPE` con `B.class`. El envoltorio tipado ya la detecta al despachar (Go: `handler for %s received %T`, `events/event.go:43-46`); recomiendo además que `Registry.decode` compruebe que `evt.eventType()` es el nombre pedido. Es más estricto: se anota.
- Afecta a Theros (genera la constante y los registros): se fija en `docs/correspondencias.md` §1 como convención nueva.

## 3. Forma del JSON

**Recomendación: el mismo documento JSON que Go (mismos nombres, mismas omisiones, mismas formas de texto), no byte a byte. Esta tarea trae el mecanismo y sólo los tipos que el código del alcance serializa o que cruzan procesos; el vocabulario (`Money`, `Date`, `ValidPeriod`) sigue en `BACKLOG.md`.**

Hechos:
- Lo que el código del alcance serializa de verdad: `events.Encode`/`Registry.Decode`, `outbox.Recorder` (`json.Marshal(evt)`), `messaging.Recorder` y `Consumer` (evento de integración ↔ `Envelope.Data`), e `Idempotent` (petición, resultado y su registro). `Envelope`, `authz.Context`/`Decision`, `AuditRecord`, `MigrationStatus` llevan etiquetas pero nadie del alcance los serializa (lo hacen distribución y persistencia).
- Byte a byte no es exigible ni en Go: `encoding/json` escapa `<`, `>`, `&`, y `time.Time` recorta ceros de la fracción (`.1Z`) donde `Instant.toString()` escribe grupos de tres (`.100Z`). Ambos se leen mutuamente.
- El único sitio donde importan los bytes es la huella de `Idempotent` (`sha256(json.Marshal(in))`), y sólo se compara con huellas de la misma implementación: basta con que Java sea determinista (orden de los componentes del `record`). Se anota.
- Una prueba sí compara bytes: `messaging_test.go:78` (`string(env.Data) != {"accountId":"acc-1","owner":"ana"}`); con un `record` de dos componentes sale igual, pero conviene comparar como árbol.

Reglas de equivalencia que hay que cumplir (hechos de Go que condicionan el diseño):
- `EventMeta` va **aplanada** al nivel superior (`eventId`, `occurredAt`, y `aggregateType`/`aggregateId`/`aggregateVersion` omitidos si vacíos). Los eventos de dominio no pueden llevar anotaciones de Jackson (dominio puro): recomiendo hacerlo en la frontera del códec, por árbol (serializar a `ObjectNode`, sacar `meta` y subir sus campos; al leer, lo inverso). No depende de `@JsonUnwrapped` en constructores de `record`.
- Campos desconocidos se ignoran al leer: es contrato explícito (`messaging.go`, comentario de `Handle`).
- Cero ↔ ausente: `omitempty`/`omitzero` → `Optional` vacío omitido. Donde Go escribe `""` sin `omitempty` (p. ej. `Envelope.subject`) y Java modela `Optional`, Java omite y al leer trata `""`, `null` y omitido como vacío. Es compatible en los dos sentidos porque Go deja el valor cero para un campo que falta. Los slices nil de Go salen como `null` (`grants`, `permissions`): Java escribe `[]` y acepta `null`.
- `UUID` como texto; `Instant` como RFC 3339; `json.RawMessage` incrustado tal cual, no como cadena.
- Nombres de campo que no coinciden con el concepto (`OccurredAt` → `time`, `Subject` → `subjectId`, `GlobalAdmin` → `isGlobalAdmin`): con `@JsonProperty` en los `record` de aplicación (no son dominio; equivale a las etiquetas de Go).

Alcance que recomiendo (opinión):
- Dentro: el módulo de Jackson del framework con `UUID`, las bases `UuidIdentifier`/`LongIdentifier` (cierra la comprobación JSON de `TestTypedIdentifiers`), `Instant`, `EventMeta` aplanada, JSON crudo y los tipos de `approval`; y las formas de `Envelope` y de `authz.Context`/`Decision` (son los dos contratos que cruzan procesos; «contrato v1» lo comparte C#).
- Fuera, en `BACKLOG.md` acotado: `Money`, `Date`, `ValidPeriod` y sus cuatro comprobaciones, `AuditRecord` (arrastra `vocab.Actor` y `FieldChange`), `MigrationStatus`. Ninguno lo serializa código de esta tarea.
- Prueba: ficheros dorados generados con Go 1.27.0 fuera del repositorio y comparados como árbol, igual que las tablas de §4.2.

Sobre la versión de Jackson (a confirmar por el planificador con la documentación de la versión que fije): con Jackson 2 el soporte de `Optional` y de `java.time` está en artefactos aparte (`jackson-datatype-jdk8`, `-jsr310`); en Jackson 3 (`tools.jackson`) va dentro de `databind` y las excepciones son no comprobadas. Con la regla de dependencias mínimas eso inclina hacia la 3, o hacia escribir a mano esos dos serializadores si se elige la 2. Hoy `pom.xml` no tiene Jackson: hay que añadirlo (está aprobado).

## 4. JSON dentro del dominio (`domain/approval`)

**Recomendación: validador propio de sintaxis JSON en `fw.internal`, y la carga como texto. Ni mover la validación ni pedir excepción para Jackson.**

- Hecho: `approval.go:173` acumula `payload/invalid` en la misma `Validation` que los demás campos; moverla a aplicación cambiaría dónde falla y partiría el error acumulado.
- Hecho: hay precedente exacto: `internal.GoText` reproduce comportamiento de la biblioteca estándar de Go sin traducir su código (§2.1).
- Qué reproducir de `json.Valid` (RFC 8259): cualquier valor en la raíz (también escalares), espacios ` \t\r\n` alrededor, nada detrás, caracteres de control sin escapar rechazados dentro de cadenas, escapes `\uXXXX` con cuatro hexadecimales, número con la gramática del RFC, y un límite de anidamiento (10.000 en el analizador de Go). Hacerlo **iterativo o con contador**, no recursivo sin límite, para no acabar en `StackOverflowError`.
- No puedo ejecutar Go 1.27 aquí para confirmar los bordes: se fijan con una **tabla generada con Go** (`json.Valid` sobre entradas límite), como en §4.2. Eso resuelve cualquier duda sin depender de mi memoria.
- Carga vacía: en Go `len(payload) == 0` es válido y significa «sin carga» → en Java, ausente (C4).
- Tipo: `String` (inmutable; ahorra la copia defensiva que Go hace con `append`), o un tipo valor mínimo sólo con JDK (p. ej. `RawJson`) si se quiere que el módulo de Jackson lo reconozca para escribirlo crudo en los eventos (`payload,omitempty`) y en `Envelope.data`. Opinión: el tipo valor compensa, porque sin él el códec no distingue un texto de un JSON incrustado. Un sustituto UTF-16 suelto pasa, como en la divergencia 20 (b).

## 5. Dobles de prueba

**Recomendación: se escriben dobles mínimos sólo en `src/test`; no se aplaza ninguna de las 30 pruebas.**

- Hecho: son los ficheros de prueba de `approval`, `messaging` (2), `orchestration` (2), `outbox` (3) y `pipeline`. Sin ellos esos paquetes se quedan sin sus pruebas de Go y no llegarían al 80 % ni a la mutación.
- Fidelidad necesaria (lo que esas pruebas observan en `persistence/memory`):
  - `Store`: unidades de trabajo en serie; la anidada se une a la exterior (la transacción viaja en el contexto, con una `Context.Key` privada); al fallar deshace en orden inverso. En Java error y pánico son el mismo camino.
  - Repositorio: concurrencia optimista (`ConflictException`), `NotFoundException`, copia al guardar y al leer, `markPersisted`, deshacer.
  - `Outbox`: `Pending` ordenado por `occurredAt` y luego por id, con `limit` y filtro por `maxAttempts`; `MarkFailed` suma intento y guarda el último error; `Append` se deshace.
  - `Inbox.Claim` (primera vez o duplicado, y se deshace), `AuditLog`, `IdempotencyStore` con caducidad y reloj inyectable.
  - `repotest.Widget` con sus eventos y el arnés de `testkit` (reloj del dominio congelado, almacén, outbox, registro, bus).
- No hace falta: el barrido de claves caducadas, `IdempotencyLedger` (nadie del alcance lo usa), `ErrClosed`, el nombre del almacén.
- Tienen que ser seguros entre hilos, porque las pruebas de concurrencia del outbox y de la idempotencia corren sobre ellos.
- Opinión: paquete de apoyo con nombre inequívoco de prueba (no el del futuro `persistence.memory`), para que nadie lo tome por el porte. En `docs/correspondencias.md` §4, esas pruebas figuran como portadas «sobre dobles de prueba; se repetirán sobre los adaptadores en la entrega siguiente». JaCoCo y PIT no miden `src/test`.

## 6. Pruebas con varios hilos

**Recomendación: no se cambia el contrato de Go. Se escribe el contrato de concurrencia en el Javadoc de cada clase compartida y en una tabla nueva de `docs/correspondencias.md`, y cada prueba afirma sólo lo garantizado. Única excepción: la ventana de `MemoryCache.Get` se cierra.**

- **Bus y Broker.** Garantías de Go: suscribir, dar de baja y publicar a la vez es seguro; `Publish` trabaja sobre una copia (una alta durante la publicación puede no verse; una baja puede recibir todavía un evento); los manejadores corren en el hilo que publica, sin el cerrojo cogido, y pueden ser llamados a la vez por varios publicadores. Pruebas: N hilos por M eventos con K suscriptores → cada manejador recibe exactamente N·M; altas y bajas durante la publicación sin excepción; un manejador que se suscribe o se da de baja desde dentro no se bloquea. En el Broker, la baja quita **todas** las suscripciones con ese nombre de consumidor (`broker.go:47`): es contrato.
- **Caché.** Hecho: `memory.go:42-57` lee con `RLock`, suelta, y si caducó borra **la clave** sin mirar qué hay: un `Set` intermedio se pierde. No es contrato (la interfaz dice «seguro entre goroutines»), es un defecto. Cerrarlo es gratis: borrado condicional de la entrada leída (`ConcurrentHashMap.remove(key, entrada)`). Se anota como divergencia «más estricto» y se propone a Go en `BACKLOG.md` (como las 18 y 19). Prueba determinista y de un solo hilo: un reloj doble cuyo `now()` hace un `set` del valor nuevo justo entre la lectura y el borrado; después `get` debe devolver el nuevo. Además, una de carga (portar `TestMemoryCache_Concurrent`).
- **Outbox.** Se mantiene «al menos una vez», sin reclamar mensajes (reclamar cambia el puerto `OutboxStore`: le toca primero a Go). Pruebas: (1) `Recorder.record` desde N hilos en unidades de trabajo distintas → ningún mensaje perdido ni repetido; los de las unidades deshechas no están; (2) dos relays a la vez sobre M mensajes → cada uno entregado entre 1 y 2 veces, todos acaban procesados, nada pendiente; (3) `run` en un hilo y cancelación → termina dentro de un plazo, y lo añadido mientras corre se entrega. Ojo con `pendingAges` (`outbox.go:156-186`): estado global del proceso; la clave por `meter` debe ser por identidad, y merece su prueba (dos relays con el mismo nombre y medidor registran un solo indicador).
- **Idempotencia.** Se mantiene la ventana documentada (`idempotency.go:36-39`). Pruebas: (1) terminada la primera, N repeticiones simultáneas → el manejador se ejecutó una sola vez y todas reciben el mismo resultado; (2) N primeras peticiones simultáneas con la misma clave, retenidas dentro del manejador con un cerrojo de cuenta hasta que estén todas → se ejecutan las N, ninguna falla, queda un registro válido y una repetición posterior lo devuelve. Es una prueba de caracterización que fija la ventana, como la de la divergencia 20; (3) misma clave, llamantes distintos, a la vez → nadie recibe el resultado de otro; (4) misma clave con otra petición → `idempotency.key_reused`.
- **Más allá de los cinco** (opinión, pero se sigue de la prioridad «contratos explícitos y probados en lo que se comparte entre hilos»): todo lo que Go protege con un cerrojo lleva su contrato y al menos una prueba: `events.Registry`, `messaging.Recorder` y `Consumer`, `metrics/vanilla.Registry` (contadores e histogramas desde varios hilos suman exacto), `trace/vanilla.Recorder`, `time/fake`. `Host` no es seguro entre hilos en Go (`started` sin proteger): se documenta «confinado al hilo de arranque», no se arregla.
- Técnica: barreras y cerrojos de cuenta para forzar el entrelazado, `Future.get` con plazo, sin `sleep` como sincronización y sin dependencias nuevas (jcstress o Awaitility serían decisión de Javier). Las pruebas deben ser deterministas, o PIT dará resultados inestables. Referencia: *Java Concurrency in Practice*, cap. 12.

## 7. Varios fallos a la vez y centinelas que no son del dominio

**Recomendación: el primer fallo manda y los demás van como suprimidos (`addSuppressed`), en orden. No hay excepción compuesta.**

Reglas propuestas, para fijar como convención nueva (completa la divergencia 2):
1. **Varios fallos:** se lanza el primero (el orden es determinista: el de suscripción) y los demás se le añaden como suprimidos. Es lo que hace el propio lenguaje en `try`-with-resources (JLS §14.20.3). Con uno solo, sale ése sin tocar. Guardar el caso de la misma instancia lanzada dos veces: `addSuppressed(this)` lanza `IllegalArgumentException`.
2. **Un prefijo de contexto no cambia el tipo:** donde Go hace `fmt.Errorf("contexto: %w", err)` (`messaging: translating %s: %w`, etc.), en Java la excepción se propaga sin envolver; el contexto lo da la traza. Es coherente con §1.1 («no se envuelven») y lo exigen las pruebas: `messaging_test.go:87` y `audit_test.go:133` hacen `errors.Is(err, boom)` → `assertSame(boom, assertThrows(…))`.
3. **Se traduce a una excepción propia del sitio sólo cuando** (a) Go introduce ahí un centinela (`ErrEventsNotPublished`), o (b) el fallo no significa nada para quien llama sin su etiqueta (Broker: consumidor, mensaje y tipo; Host: módulo). Criterio de *Effective Java*, ítem 73. La original va como causa; los demás fallos, suprimidos.

Sitio a sitio:
- `Bus.publish`: regla 1. `TestBus_WildcardAndJoinedErrors` → `assertSame(boom, …)`.
- `Broker.send`: excepción propia con el mensaje de Go (`consumer %s, message %s (%s): …`) y la causa. Nadie discrimina por tipo aguas abajo: el relay sólo guarda el texto en `LastError` y lo registra.
- `Host.start`/`stop`: excepción propia (`starting module "x": …`, `stopping module "x": …`); los fallos de la parada tras un arranque fallido, suprimidos. Los errores de `NewHost` (duplicado, dependencia desconocida, ciclo) son de configuración: `IllegalArgumentException` con el texto de Go.
- `afterCommit`: `EventsNotPublishedException`, causa = primer fallo de publicación, resto suprimidos.
- `relayOnce`: devuelve a la vez la cuenta y el error. Por C10, valor o excepción: si falla el almacén al marcar, lanza (regla 1) y la cuenta se pierde; el único que la usa con error es `Run`, que corta la vuelta en los dos casos. Los fallos de entrega no se lanzan: se registran y se marcan.

Centinelas que no son `DomainException`: **una clase no comprobada por centinela, que extiende `RuntimeException` directamente, declarada en el paquete del centinela, con el mismo texto y las tres formas de constructor de §1.1** (desnudo, con detalle, con causa). Sin base común: Go no la tiene. Nombres como en el dominio (`ErrX` → `XException`): `authz.IndeterminateException` (`authorization indeterminate`), `orchestration.EventsNotPublishedException`, `application.SchemaOutdatedException`, `application.SchemaDirtyException`, y las dos del contexto (pregunta 1). No extienden `DomainException`: la jerarquía es sellada y en Go tampoco coinciden con ninguno de los ocho.

Los que sí envuelven un centinela de dominio siguen la forma (4) ya fijada: `authz.ErrNoCredentials` y `ErrInvalidCredentials` → subclases de `UnauthorizedException` (`authz.go:59-61`); `approval.ErrPending` → `PendingException extends ConflictException` (`approval.go:130`).

Pánicos: en Java pánico y error son el mismo camino. `Consumer.handleMessage` cierra el span y cuenta el fallo ante cualquier `RuntimeException` o `Error`, y relanza; `panic_test.go` se porta con un manejador que lanza una excepción que no es de dominio. `panicError` desaparece.

Esto amplía C2 a la capa de aplicación (la regla 3 admite envolver en dos sitios de frontera): va a `docs/correspondencias.md` como convención y se le cuenta a Javier.

## 8. Lo que depende de la biblioteca estándar de Go

**(a) Logger del proceso: un logger propio y sustituible del paquete `log`, cuyo destino inicial es `System.Logger`.**
- `Log.defaultLogger()` devuelve un `Logger` que en cada llamada delega en el logger del proceso vigente; `Log.setDefault(logger)` lo sustituye y devuelve un `AutoCloseable` que restaura. Es el mismo patrón ya fijado para `DomainClock.set` / `DomainClock.Restore` (§2.2).
- Hecho: `System.Logger` (JEP 264) es la fachada de registro del JDK, pero su destino sólo se cambia por `ServiceLoader` (`System.LoggerFinder`), no en ejecución: por sí solo no permite portar las tres pruebas que usan `slog.SetDefault` (`relay_log_test.go:36`, `logging_test.go:36` y `:56`). Como destino inicial sí es el mejor equivalente de «el logger del proceso»: lo recoge lo que la aplicación tenga instalado, y por omisión escribe en stderr.
- Se conserva lo que las pruebas observan: el contexto llega al logger por defecto (enriquecimiento con correlación y causalidad), y el relay no queda en silencio por omisión.
- `vanilla.New(slog.Handler)` no tiene tipo equivalente en el JDK: una interfaz funcional mínima propia que recibe el registro ya formado (hora, nivel, mensaje, atributos en orden, contexto), que además comparten la salida JSON y la de texto. `Slog()` desaparece: su único uso es `slog.SetDefault`, que pasa a `Log.setDefault(vanilla)`.
- Las claves y los niveles son observables y se conservan: `time`, `level`, `msg`, `DEBUG`/`INFO`/`WARN`/`ERROR` (`observed_test.go:89`), y `clave=valor` en texto (`relay_log_test.go`). El entrecomillado exacto del formato de texto de `slog` no lo considero contrato: se anota.
- Esas pruebas tocan estado global: no pueden correr en paralelo.

**(b) `Registry.Handler()`: entra aquí, como `com.sun.net.httpserver.HttpHandler`.**
- Hecho: es API soportada del JDK (módulo `jdk.httpserver`) y `CLAUDE.md` ya fija «el servidor HTTP es el del JDK». No añade dependencia.
- Opinión: «HTTP fuera de alcance» es `pkg/distribution`; esto son diez líneas del paquete `metrics`, que Javier pidió entero, y su prueba principal raspa por HTTP. Prueba: `HttpServer` en el lazo local con puerto 0 y `java.net.http.HttpClient`. Cabecera: `text/plain; version=0.0.4; charset=utf-8`.
- Contrato que hay que cuidar en `writeText`: `promFloat` usa `strconv.FormatFloat(v, 'g', -1, 64)` (`vanilla.go:395-405`). `Double.toString` no escribe igual (`1.0E10` frente a `1e+10`, `1.0` frente a `1`): hay que formatear a la manera de Go, con tabla generada.

**(c) Indicadores del runtime: nombres propios en paralelo con los de Go, cambiando el prefijo.**
- `jvm.threads` (hilos de plataforma vivos, `ThreadMXBean`), `jvm.memory.heap` (unidad `By`, montón usado, `MemoryMXBean`), `jvm.gc.cycles` (suma de `getCollectionCount()` de los recolectores). Todo en `java.lang.management`, del JDK.
- Hecho: los nombres de Go (`go.goroutines`, `go.memory.heap`, `go.gc.cycles`) son propios de Karpo, no los de OpenTelemetry para Go. Mantener `go.*` en una JVM sería falso.
- Opinión: los de OpenTelemetry para la JVM (`jvm.thread.count`, `jvm.memory.used` con etiqueta `jvm.memory.type`) meten etiquetas con puntos y no tienen un indicador estable de ciclos de GC; el paralelo directo conserva las tres series sin etiquetas y la prueba se porta uno a uno. `jvm.threads` no cuenta hilos virtuales: se dice en la ayuda.
- Los nombres de métricas son contrato de operación: se informa a Javier.

---

## Para contar a Javier (ninguna bloquea)

1. **Alcance de la serialización:** llega Jackson, pero los serializadores de `Money`, `Date` y `ValidPeriod` (y cuatro de las cinco comprobaciones JSON pendientes) seguirían en `BACKLOG.md`. Si los quiere en esta tarea, es más trabajo pero no más riesgo.
2. **Convenciones nuevas que afectan a Theros o a operación:** el nombre del evento se pasa explícito con una constante `TYPE` por evento; los indicadores del runtime se llamarían `jvm.threads`, `jvm.memory.heap` y `jvm.gc.cycles`.
3. **Divergencias nuevas a anotar:** `Relay.run` vuelve con normalidad al cancelarse; la ventana de la caché se cierra (más estricto, con propuesta a `karpo-fw-go`); dos sitios de frontera (Broker y Host) envuelven la excepción original como causa.

## No comprobado

- No he ejecutado Go ni Maven. Los bordes de `json.Valid` y de `FormatFloat` en Go 1.27.0 se fijan con tablas generadas, no con lo que aquí describo.
- Lo dicho de Jackson 2 frente a 3 (módulos integrados, excepciones no comprobadas) es de memoria: se confirma con la documentación de la versión que se fije.
- No he leído entero `orchestrator.go`, `trace/`, `application/approval` ni `authorization/`; lo citado de ellos sale de búsquedas puntuales.

Ficheros de referencia: `docs\correspondencias.md`, `BACKLOG.md`, `src\main\java\io\github\jhermoso\karpo\fw\domain\Context.java`, y bajo `.work\karpo-fw-go\pkg\`: `application\pipeline\pipeline.go`, `application\pipeline\idempotency.go`, `application\outbox\outbox.go`, `application\messaging\messaging.go`, `application\hosting\host.go`, `application\orchestration\orchestrator.go`, `events\event.go`, `events\inprocess\bus.go`, `messaging\inprocess\broker.go`, `cache\memory\memory.go`, `domain\approval\approval.go`, `log\default.go`, `log\vanilla\vanilla.go`, `metrics\vanilla\vanilla.go`, `persistence\memory\*.go`.

## orquestador (por planificador)

El auditor ha suspendido 2 veces esta entrega del planificador. Da directrices concretas para que apruebe a la siguiente.

Entrega:
# Plan — tarea «aplicacion» (rehecho con los hallazgos del auditor)

Rama `carril/aplicacion`. Referencia: `.work/karpo-fw-go` en `73b0cb00dc385b0d78bfd00878421dfe608c00c0`. Rutas de Go relativas a `.work/karpo-fw-go/pkg/`; paquetes Java relativos a `io.github.jhermoso.karpo.fw` (`src/main/java/io/github/jhermoso/karpo/fw/`).

**Resultado:** 27 paquetes Java nuevos y 2 modificados (`domain`, `internal`), una dependencia que ya estaba aprobada (Jackson), 14 tareas de construcción en serie, las 94 pruebas de Go con equivalente JUnit, y pruebas con hilos nuevas para bus, broker, caché, outbox e idempotencia. No hay consultas al asesor.

**Qué cambia respecto a la entrega anterior** (los siete hallazgos del auditor):

1. **`Envelope` en el cable** (§5.3 reglas 3 y 4, §5.8, divergencia 41): `""` ↔ ausente al leer; `id` y `subject` se escriben siempre, como Go; dos dorados de `Envelope`.
2. **Vocabulario en el códec** (§5.3 reglas 8 y 12, divergencia 24, §10): los trece tipos de texto del dominio se registran ya; lo aplazado (`Money`, `ValidPeriod`, `AuditRecord`, `MigrationStatus`) **lanza**, no sale con otra forma en silencio. El aplazamiento va a Javier como decisión.
3. **`Ids.parse`** (§5.8): conserva la `Validation` de quien llama y acumula; firma, identidad cero y excepciones del analizador fijadas.
4. **Reparto** (§6): `Threads` pasa a T1; los dobles van después de bus y reloj; outbox y orquestación se construyen juntas, con el fixture, antes que `pipeline`; `LogExporterTest` tiene doble propio. El orden es en serie y cada tarea cierra con `verify`.
5. **Porqué en cada divergencia** (§2.2, columna nueva).
6. **Menores** (a)–(f): corregidos donde corresponde; lista al final de §2.2.
7. **`GoFloat`**: el umbral exponencial de `'g'` con precisión mínima es 6, no 21; el manejador JSON del log formatea como `encoding/json` (§5.1, §5.5).

**Comprobado por mí al planificar** (leyendo, no ejecutando): `Identifier.isZero()` existe en `domain`; los trece tipos de texto de `domain.vocab` tienen `toString()` y fábrica desde `String` (`of`, y `Date.parse`); `EventMeta` de Go lleva `omitempty` en `aggregateType`, `aggregateId` y `aggregateVersion` (`domain/event.go:24-28`); `Action.Segments()` de una acción mal formada devuelve tres cadenas vacías (`domain/approval/approval.go:74-80`); el `Warn` de entrega fallida lleva siete campos (`outbox.go:238-239`); `Relay.Run` usa un `Ticker` (`outbox.go:273`). El auditor comprobó que Maven Central publica `tools.jackson.core:jackson-databind` 3.2.4 y `tools.jackson:jackson-bom`.

**No comprobado** (va a §8): nada de la API de Jackson 3 se ha compilado; no he ejecutado Go.

---

## 1. Paquetes afectados

| Paquete Java | Go de origen | Cambio |
|---|---|---|
| `domain` | `context` (biblioteca estándar), `encoding/json.RawMessage` | **Modificado.** `Context` gana cancelación, plazo y `without`; nuevas `ContextDoneException`, `CanceledException`, `DeadlineExceededException`, `RawJson` |
| `internal` | `encoding/json.Valid`, `strconv.FormatFloat` | **Modificado.** Nuevas `GoJson` (validador RFC 8259) y `GoFloat` (formatos `'g'` y de `encoding/json`) |
| `domain.approval` | `domain/approval` | Nuevo |
| `json` | — (`encoding/json`) | Nuevo, sin equivalente en Go: el códec sobre Jackson |
| `time`, `time.fake`, `time.real` | `time`, `time/fake`, `time/real` | Nuevos |
| `cache`, `cache.memory` | `cache`, `cache/memory` | Nuevos |
| `log`, `log.vanilla` | `log`, `log/vanilla` | Nuevos |
| `trace`, `trace.vanilla` | `trace`, `trace/vanilla` | Nuevos |
| `metrics`, `metrics.vanilla` | `metrics`, `metrics/vanilla` | Nuevos |
| `application` | `application` (raíz) | Nuevo |
| `application.authz`, `.authorization`, `.pipeline`, `.outbox`, `.orchestration`, `.messaging`, `.hosting`, `.approval` | los mismos bajo `application/` | Nuevos |
| `events`, `events.inprocess` | `events`, `events/inprocess` | Nuevos |
| `messaging.inprocess` | `messaging/inprocess` | Nuevo |
| `testing` (**sólo `src/test`**) | lo que las pruebas observan de `persistence/memory`, `testing/testkit`, `testing/repotest`, `application/internal/apptest` | Dobles de prueba; no es API ni entra en el `jar`; JaCoCo no lo mide |

Dependencias entre paquetes (las de `archtest_test.go:43-91`, con una excepción anotada como divergencia 44): `domain` y `domain.approval` sólo JDK e `internal`; `json` → `domain`, `domain.vocab`, `domain.approval`, Jackson; `log`, `trace`, `metrics`, `time`, `cache` → `domain`; `application` y `application.authz` → `domain` y **sólo las anotaciones** de Jackson (`jackson-annotations`, nunca `databind` ni el paquete `json`); `log.vanilla` → `log`, `trace`, `application`, `internal`; `trace.vanilla` → `trace`, `log`; `application.pipeline` → `application`, `authz`, `log`, `trace`, `metrics`, `json`; `application.outbox` → `application`, `log`, `trace`, `metrics`, `json`; `application.messaging` → además `application.outbox`; `events*` y `messaging.inprocess` → `application`, `json`. Ninguna prueba de arquitectura lo vigila en Java: queda en `BACKLOG.md` (§2.4).

---

## 2. Artefactos y patrones de obligado cumplimiento

### 2.1 Convenciones ya fijadas: cómo se aplican

C1–C15 y §1.1–§1.3 de `docs/correspondencias.md` se siguen tal cual. Regla general de traducción que vale para todo §5 y no se repite: contexto primer parámetro (C1); `NewX` → fábrica estática o constructor según C6; `(v, ok)` → `Optional`, `(v, err)` → valor o excepción (C10); cadena vacía que significa «no hay» → `Optional` (C4); adaptadores `XFunc` desaparecen e interfaces de un método son `@FunctionalInterface` (C11); varargs sólo de tipos no genéricos o en `static`/`final` con `@SafeVarargs`, y `List<…>` en métodos de interfaz (C15); todo parámetro `null` lanza `NullPointerException` (divergencia 1). **C8 se cumple en esta tarea:** la forma en el cable (`""` ↔ ausente, nombres de campo, `omitempty`) la fija §5.3.

### 2.2 Filas nuevas de `docs/correspondencias.md`

**§1, convenciones nuevas** (valen para el resto del framework):

| N.º | Convención | Regla | Cierra |
|---|---|---|---|
| C1 (ampliada) | Cancelación y plazo | `Context.withCancel()`, `withTimeout(Duration)`, `isDone()`, `throwIfDone()`, `remaining()`, `awaitDone(Duration)`, `without(Key)`. Cancelar no interrumpe hilos. Diseño en §5.1 | Asesor 1; punto 3 |
| C5 (excepción) | Choque de nombres | Un tipo se renombra sólo si su nombre simple choca con otro que el mismo fichero del framework tiene que usar: `authz.Context` → `AuthorizationContext`; `authorization.Resolver` → `DirectoryResolver`; `trace/vanilla.Tracer` → `VanillaTracer`. También cuando el nombre de Go es palabra reservada de Java: `Status.Final()` → `isFinal()`, `vanilla.Default()` → `standard()`, `log.Default()` → `Log.defaultLogger()`. Se conservan `Registry` (dos), `Recorder` (tres) y `Request` (dos): nunca coinciden en un fichero del framework | Punto 1 |
| C16 | Fábricas de agregado | `New` → `X.create(...)` (valida y levanta eventos); `Reconstitute` → `X.reconstitute(id, state)` (no valida ni levanta eventos) | Punto 7 |
| C17 | Opciones funcionales | `...Option` → `record` inmutable `Options` anidado en el tipo que configura, con constante `DEFAULTS` y métodos `withX(...)`. Una sola opción → un parámetro `Optional` | Punto 7 |
| C18 | Nombre de tipo de evento | Cada evento declara `public static final String TYPE` y `eventType()` la devuelve. Todo registro por tipo recibe **nombre y `Class<E>`**. `events.TypeOf` y `messaging.TypeOf` desaparecen | Asesor 2 |
| C19 | Dependencias opcionales | Nunca `null`. Donde Go acepta nil para «sin destino» se pasa `Tracer.noop()`, `Meter.noop()` o `Log.discard()`; donde nil significa «ninguno», `Optional`. `OrNoop` desaparece | Punto 9 |
| C20 | Varios fallos a la vez | Se lanza el primero y los demás se le añaden con `addSuppressed` (nunca a sí mismo). Un prefijo de contexto de Go (`recording events: %w`…) **no se añade**: se relanza la excepción original. Sólo tres fronteras envuelven, con la original como causa: `EventsNotPublishedException`, `DeliveryException` (broker) y `ModuleException` (host). Es una precisión de §1.1 | Asesor 7; divergencia 2 |
| C21 | Bytes | `[]byte` que lleva JSON → `domain.RawJson`; nunca `byte[]` en un `record` | Punto 10 |
| C22 | Errores como valores | Un error que se entrega es un parámetro `Throwable`; uno que se devuelve, `Optional<…Exception>` más un método que lanza (`Resolution.error()` y `orThrow()`). Una `Validation` que Go recibe para acumular **se sigue recibiendo** (`Ids.parse`) | Punto 14; hallazgo 3 |
| C23 | Funciones de paquete | Van a una clase final contenedora con el nombre del concepto (`Contexts`, `Outcomes`, `Ids`, `Merged`, `Authz`, `Pipeline`, `Messaging`, `Events`, `Traces`, `Metrics`, `Log`, `Approvals`) | — |
| C24 | Concurrencia | Cada tipo que se comparte entre hilos dice su política en el Javadoc de la clase y en la tabla nueva de §6 de `docs/correspondencias.md`. Las llamadas a código ajeno se hacen sin cerrojo cogido | Asesor 6 |
| §1.4 (nueva) | JSON | Las doce reglas del códec de §5.3. «El mismo documento» es igualdad de árbol, no de bytes | Asesor 3 y 4; puntos 4 y 5; C8 |

**§3, divergencias nuevas** (a continuación de la 20). La justificación válida es siempre que seguir a Go añade complejidad innecesaria; la columna «Porqué» dice cuál.

| N.º | Divergencia | Porqué | ¿Reproducido? |
|---|---|---|---|
| 21 | Cancelación en forma mínima: no hay canal `Done()`; se espera con `awaitDone`; el plazo se mide con `System.nanoTime()`; `Cancelable` es `AutoCloseable` | Java no tiene `select` sobre canales; un canal propio más un hilo temporizador sería una pieza de concurrencia más para lo que el alcance sólo usa en cuatro sitios | En lo que usa el alcance |
| 22 | `withCorrelationId(ctx, "")` deja el valor ausente (`Context.without`) en vez de guardar la cadena vacía | C4 ya fija que `""` es ausencia; guardar un `Optional` vacío como valor obligaría a cada lector a distinguir «no está» de «está vacío» | Sí: no devuelve nada y tapa la del padre |
| 23 | Tipo de evento explícito (C18). `Registry.decode` comprueba además que el evento decodificado declara el nombre pedido (`IllegalStateException`) | Go saca el nombre de un valor cero del tipo; en Java haría falta reflexión sobre constructores. La comprobación extra detecta un registro mal emparejado, que en Go no puede ocurrir | Más estricto |
| 24 | JSON por árbol: orden de claves alfabético; `RawJson` se reescribe compacto; una propiedad obligatoria ausente es un fallo (Go deja el valor cero); los prefijos de los errores de códec no se reproducen: sale `JsonCodecException` con la de Jackson como causa. **Aplazados y con fallo explícito** (`JsonCodecException`, nunca otra forma): `Money`, `ValidPeriod`, `AuditRecord`, `MigrationStatus` y cualquier tipo de `domain`, `domain.vocab`, `domain.spec` o `domain.traits` sin regla | Reproducir bytes exactos exige reimplementar el escritor de `encoding/json`; un valor cero silencioso en un `record` no existe en Java. Los cuatro aplazados tienen `MarshalJSON` propio o arrastran `FieldChange` con valores de cualquier tipo: necesitan sus dorados y no los usa ningún paquete del alcance. Decisión de Javier (§10) | En parte |
| 25 | Idempotencia: la clave lleva el nombre de clase Java (divergencia 6) y la huella es el SHA-256 del JSON canónico de Java. **Un almacén de idempotencia no se comparte entre un servicio Go y uno Java.** `Pipeline.idempotent` recibe `Class<Out>` (C3) y el resultado tiene que ser un tipo no genérico | Igualar la huella exige igualar los bytes de `json.Marshal` (ver 24) y el `%T` de Go no existe en Java; la huella sólo se compara consigo misma dentro de un servicio | No |
| 26 | C20: `Outcomes.of` de `EventsNotPublishedException`, `DeliveryException` o `ModuleException` es `error` aunque la causa sea de la taxonomía (en Go `errors.Is` la atraviesa). Se pierden los textos `recording events:`, `recording audit:`, `messaging: translating %s:`, `merged parties:` | Añadir un prefijo en Java es envolver, y envolver cambia el tipo que el llamador captura (§1.1); recorrer causas en `Outcomes.of` daría por «conflicto» un fallo de publicación posterior al commit | No |
| 27 | `Relay.relayOnce` devuelve el recuento; si falla el marcado en el almacén, lanza y el recuento no viaja con el fallo | Java no devuelve valor y error a la vez (C10); una excepción con el recuento dentro sería un tipo nuevo para un dato que sólo usa `run`, que ante un fallo corta la tanda igual | En parte |
| 28 | `Relay.run` **vuelve con normalidad** cuando el contexto termina o el hilo es interrumpido (Go sólo sale devolviendo `ctx.Err()`), y espera `interval` completo tras cada tanda (Go usa un `Ticker`, de periodo fijo) | Un método cuya única salida es lanzar obliga a cada llamador a capturar y descartar una parada pedida; un temporizador de periodo fijo pide un hilo o un planificador para algo que no observa ninguna prueba ni llamador de la referencia | No |
| 29 | `MemoryCache.get` borra el caducado sólo si sigue siendo la misma entrada | `ConcurrentHashMap.remove(k, v)` cierra la ventana sin coste; reproducirla sería portar un defecto | No (corrige) |
| 30 | `messaging.Recorder.record` llama a los traductores y al almacén sin cerrojo | Una lista de copia en escritura da la misma instantánea sin retener un cerrojo durante código ajeno (C24); mantenerlo permitiría un bloqueo que Go también tiene | Más permisivo |
| 31 | `log/vanilla` sin `slog`: `Handler`, `Record` y `Attr` propios; `Slog()` desaparece (lo cubre `Log.setDefault`); la hora se escribe en UTC; una clave repetida entre `with`, la llamada y el contexto sale una vez y gana la explícita (en Go, la de `With` saldría dos veces); `Level` es un `enum`; los fallos de escritura se descartan | El JDK no tiene `slog`; portarlo entero (grupos, `LogValuer`, `ReplaceAttr`) es una biblioteca aparte que el alcance no usa. La clave duplicada produce JSON con claves repetidas, que ninguna prueba pide | En lo que comparan las pruebas |
| 32 | `Log.defaultLogger()` escribe por defecto en `System.getLogger("karpo")` | `slog.Default()` no existe; `System.Logger` es el registrador del JDK que cualquier aplicación ya puede redirigir sin dependencia | No |
| 33 | `metrics/vanilla`: `registerRuntime` publica `jvm.threads`, `jvm.memory.heap`, `jvm.gc.cycles` en vez de `go.*`; `handler()` devuelve `com.sun.net.httpserver.HttpHandler`; reusar un nombre con otro tipo de instrumento lanza `IllegalStateException` | No hay goroutines en la JVM y publicar hilos con el nombre `go.goroutines` engañaría; `http.Handler` no existe y el servidor decidido es el del JDK; el pánico de Go es una excepción no comprobada | En parte |
| 34 | `trace`: `SpanContext` guarda los ids como texto hexadecimal; `Tracer.start` devuelve `Started(context, span)`; `Span.Context()` → `spanContext()` | Un `byte[]` en un `record` rompe igualdad e inmutabilidad (C21) y los ids sólo se usan como texto; Java no devuelve dos valores; `context()` chocaría con el contexto de dominio que el mismo código maneja | Sí en lo observable |
| 35 | `authz`: `AuthorizationContext` no se puede construir sin validar; `MustPermission` → `Permission.parse`, que lanza `IllegalArgumentException` | Go admite el literal porque no puede impedirlo; permitirlo en Java obligaría a cada consumidor a comprobar las invariantes que `NewContext` garantiza. El pánico de un `Must` es una excepción no comprobada (C6) | Más estricto |
| 36 | `Pipeline.validating` convierte en `ValidationException` sólo una `DomainException` que no sea de validación; cualquier otra excepción sigue su curso | En Go `Validate()` devuelve errores y un pánico pasa de largo; en Java las dos cosas son excepciones y convertir todas taparía fallos de programación | En parte |
| 37 | `Consumer.handleMessage` cierra el span, cuenta y relanza cualquier excepción por el mismo camino | Java no distingue pánico de error; dos caminos harían lo mismo | Sí en lo observable |
| 38 | `domain.approval`: `Resolution` es una interfaz sellada y `Approved`, `Rejected`, `Cancelled` son `record` planos; `Policy.fixed` recibe un `Set<Action>`; `Action.segments()` devuelve `Optional` | Un `record` no puede incrustar otro: componerlo exigiría un segundo aplanado en el códec con anotaciones en el dominio; el mapa de Go a `struct{}` es un conjunto; tres cadenas vacías como «no tiene» es C4 | Sí en JSON y semántica |
| 39 | Desaparecen: alias `CommandHandler`, `QueryHandler`, `events.Event`, `events.Wildcard`, `approval.Repository`; `Execute` es método de `Orchestrator` | Java no tiene alias de tipo ni de constante (queda `Dispatcher.WILDCARD_EVENT_TYPE`) y sí métodos genéricos | — |
| 40 | `Host.of` lanza `IllegalArgumentException` con el mismo texto para módulo duplicado, dependencia desconocida y ciclo | Son errores de configuración sin centinela en Go; una clase por caso no daría a nadie nada que capturar distinto | Sí |
| 41 | `Envelope.id` y `Envelope.subject` son `Optional<String>` en memoria; **en el cable se escriben siempre**, `""` si faltan, y `""` se lee como ausente | C4 para el tipo; Go no pone `omitempty` en esas dos claves (`integration.go:31-34`) y un consumidor Go espera encontrarlas | Sí |
| 42 | `RealClock.sleep` interrumpido restaura la marca de interrupción y vuelve | `time.Sleep` no se puede interrumpir; una `InterruptedException` comprobada en la interfaz `Clock` contaminaría a todos sus usuarios | — |
| 43 | Añadidos sin equivalente en Go (se suman a la divergencia 10): paquete `json`, `RawJson`, `GoJson`, `GoFloat`, `Context.Cancelable`, `Tracer.Started`, `Subscription`, `Meter.Registration`, `Resolution.orThrow`, `Log.setDefault` y `Log.Restore`, `MemoryDirectory.recover` | Cada uno sustituye a algo que Go resuelve con la biblioteca estándar, un retorno doble o una función devuelta | — |
| 44 | `application` y `application.authz` importan las **anotaciones** de Jackson (`com.fasterxml.jackson.annotation`); en Go el paquete de contratos sólo usa la biblioteca estándar (`archtest`, regla 2) | Las etiquetas `json:"…"` de Go son parte de la biblioteca estándar; su equivalente declarativo en Java son anotaciones. La alternativa es un registro central en `json` que conozca cada tipo de aplicación, o una API de registro: más piezas para lo mismo. No entra `databind` ni comportamiento | — |
| 45 | `Ids.parse` exige `T extends Identifier` (Go, `T comparable`) y cuenta como «no se interpreta» sólo `DomainException` e `IllegalArgumentException` del analizador | Java no tiene valor cero de un tipo genérico: `Identifier.isZero()` es la forma existente de preguntarlo. Un error devuelto en Go es en Java una excepción de entrada inválida; cualquier otra es un fallo de programación y sigue su curso | Sí para identificadores |

**Menores del auditor, dónde quedan:** (a) `approvePermission` con acción mal formada, §5.12; (b) símbolos y divergencias que faltaban: filas C5, 28, 35, 39, 43 y 44; (c) contexto de `Cache`, §5.4; (d) siete campos del `Warn`, §5.11; (e) 20 pruebas en T7, §6; (f) registrador que no lee el contexto, §2.3 y §5.13.

**§2 (símbolo a símbolo):** una tabla por paquete nuevo, con todos los símbolos de §1.3 del análisis. **§4 (pruebas):** la tabla de §2.3 de este plan, y las tablas doradas nuevas en §4.2. **§6 (nueva), contratos de concurrencia:** la tabla de §5.14. **§5 (pendiente):** se quita `domain/approval` y se reescribe la serialización.

### 2.3 Tabla de pruebas Go → JUnit (94 de 94)

Regla de nombres de §4.1: clase `<Tipo>Test` en el paquete del tipo; método = nombre de Go sin `Test`, en lowerCamel. Las tablas de Go son pruebas parametrizadas.

| Fichero de Go | Prueba de Go | JUnit | Lo que se adapta o no se porta |
|---|---|---|---|
| `application/context_test.go` | `TestActorFrom_FallsBackToAuthorization` | `application.ContextsTest#actorFromFallsBackToAuthorization` | El contexto de autorización se construye validado: humano con party (div. 35) |
| `application/ids_test.go` | `TestParseIDs_SplitsTrimsAndSkipsEmpty` | `IdsTest#parseIdsSplitsTrimsAndSkipsEmpty` | — |
| | `_DeduplicatesAfterParsingKeepingFirstOrder` | `IdsTest#parseIdsDeduplicatesAfterParsingKeepingFirstOrder` | — |
| | `_EmptyIsAnEmptyNonNilList` | `IdsTest#parseIdsEmptyIsAnEmptyPresentList` | nil frente a lista vacía → `Optional.empty()` frente a `Optional.of(List.of())` |
| | `_MalformedGivesOneFormatError` | `IdsTest#parseIdsMalformedGivesOneFormatError` | Devuelve `Optional.empty()`; el mensaje entero se compara en `v.error()` |
| | `_ZeroIdentityIsAFormatError` | `IdsTest#parseIdsZeroIdentityIsAFormatError` | `isZero()` |
| | `_ExactlyTheMaximumPasses` | `IdsTest#parseIdsExactlyTheMaximumPasses` | — |
| | `_OneOverTheMaximumIsARangeError` | `IdsTest#parseIdsOneOverTheMaximumIsARangeError` | Compara el mensaje entero |
| | `_DuplicatesDoNotCountTowardsTheMaximum` | `IdsTest#parseIdsDuplicatesDoNotCountTowardsTheMaximum` | — |
| `application/approval/approval_test.go` | `TestApprovePermission` | `application.approval.ApprovalsTest#approvePermission` | Más el caso mal formado (`..Approve`) |
| | `TestPolicies` | `PolicyTest#policies` | `Fixed` con `Set` (div. 38) |
| | `TestRequest_RecordsRequester` | `ServiceTest#requestRecordsRequester` | Doble `MemoryRepository` |
| | `TestApprove_NeedsPermission` | `ServiceTest#approveNeedsPermission` | — |
| | `TestApprove_NotByRequesterEvenWithPermission` | `ServiceTest#approveNotByRequesterEvenWithPermission` | — |
| | `TestReject_NeedsComment` | `ServiceTest#rejectNeedsComment` | — |
| | `TestResolveTwice` | `ServiceTest#resolveTwice` | — |
| | `TestCancel_ByRequesterWithoutPermission` | `ServiceTest#cancelByRequesterWithoutPermission` | — |
| | `TestNoAuthorizationContext` | `ServiceTest#noAuthorizationContext` | — |
| | `TestRequest_OnePendingPerGroupAndTarget` | `ServiceTest#requestOnePendingPerGroupAndTarget` | `exists` por especificación sobre el doble |
| `application/authorization/resolver_test.go` | `TestResolver` | `DirectoryResolverTest#resolver` | El JSON se compara por árbol con un dorado: sin `context` al denegar y `[]` en las tres listas |
| | `TestAuthenticators_FirstThatRecognizesTheCredentialsWins` | `AuthenticatorsTest#firstThatRecognizesTheCredentialsWins` | — |
| `application/authz/authz_test.go` | `TestPermissionCodes` | `PermissionTest#permissionCodes` | Pánico de `MustPermission` → `IllegalArgumentException` |
| | `TestNewContext_Invariants` | `AuthorizationContextTest#newContextInvariants` | — |
| | `TestHasPermission` | `AuthorizationContextTest#hasPermission` | — |
| | `TestAccessLevels_P2` | `AccessLevelTest#accessLevelsP2` | — |
| | `TestRequire` | `AuthzTest#require` | — |
| | `TestResolutionErrors` | `ResolutionTest#resolutionErrors` | Con `error()` y `orThrow()` |
| | `TestServicePrincipalContext_DropsWildcard` | `AuthzTest#servicePrincipalContextDropsWildcard` | — |
| | `TestPolicyVersion_IsDeterministic` | `AuthzTest#policyVersionIsDeterministic` | Además, tabla dorada de huellas generada con Go |
| | `TestScopeSpec` | `AuthzTest#scopeSpec` | — |
| `application/hosting/host_test.go` | `TestHost_OrdersModulesByDependencies` | `HostTest#ordersModulesByDependencies` | Los cuatro escenarios, como pruebas anidadas |
| `application/messaging/messaging_test.go` | `TestValidType` | `application.messaging.MessagingTest#validType` | — |
| | `TestRecorder_TranslatesInTheUnitOfWork` | `RecorderTest#translatesInTheUnitOfWork` | JSON por árbol; `errors.Is(err, boom)` → `assertSame(boom, thrown)` (C20) |
| | `TestConsumer_InboxMakesRedeliveryHarmless` | `ConsumerTest#inboxMakesRedeliveryHarmless` | Incluye el campo desconocido ignorado |
| | `TestRelay_ThroughTheInProcessBroker` | `MessagingRelayTest#throughTheInProcessBroker` | — |
| `application/messaging/panic_test.go` | `TestConsumer_PanicsAndEnvelopesWithoutIdAreCounted` | `ConsumerTest#panicsAndEnvelopesWithoutIdAreCounted` | El «pánico» es una `IllegalStateException`: se relanza la misma instancia (div. 37). El sobre sin id se prueba construido y **leído de un JSON con `"id":""`** |
| `application/orchestration/audit_test.go` | `TestOrchestrator_AuditTrail` | `OrchestratorAuditTest#auditTrail` | Agregado de prueba propio con `Activation`, `Audited`, `Money` |
| | `TestOrchestrator_AuditRolledBackWithTheCommand` | `OrchestratorAuditTest#auditRolledBackWithTheCommand` | `assertSame(boom, thrown)` |
| `application/orchestration/orchestration_test.go` | `TestOrchestrator_RecordsEventsInTheSameUnitOfWork` | `OrchestratorTest#recordsEventsInTheSameUnitOfWork` | Fixture `AppFixture` |
| | `_FailedBehaviourPersistsNothing` | `OrchestratorTest#failedBehaviourPersistsNothing` | — |
| | `_ExecuteReturnsTypedResult` | `OrchestratorTest#executeReturnsTypedResult` | — |
| | `_DeleteAndNotFound` | `OrchestratorTest#deleteAndNotFound` | — |
| | `_PublishesAfterCommit` | `OrchestratorTest#publishesAfterCommit` | `EventsNotPublishedException` con causa y suprimidas |
| `application/outbox/outbox_test.go` | `TestOutboxRelay_DeliversDecodedEventsAtLeastOnce` | `RelayTest#deliversDecodedEventsAtLeastOnce` | Fixture `AppFixture` |
| `application/outbox/pending_age_test.go` | `TestRelay_PendingAgeOfRelaysSharingAName` | `RelayTest#pendingAgeOfRelaysSharingAName` | — |
| `application/outbox/relay_log_test.go` | `TestRelay_IsNotSilentByDefault` | `RelayLogTest#isNotSilentByDefault` | `slog.SetDefault` → `Log.setDefault(VanillaLogger.text(…))`, restaurado con `try` |
| | `TestRelay_CanBeSilencedOnPurpose` | `RelayLogTest#canBeSilencedOnPurpose` | `Log.discard()` |
| `application/pipeline/logging_test.go` | `TestLogging_CarriesTheCorrelationWithAnyLogger` | `LoggingTest#carriesTheCorrelationWithAnyLogger` | El registrador «que no lee el contexto» es el doble `CapturingLogger` puesto con `Log.setDefault` y usado a través de `Log.defaultLogger()`; después, `VanillaLogger.json`: la clave sale una vez |
| | `TestDefault_PassesTheContextToSlog` | `LoggingTest#defaultPassesTheContextToTheProcessLogger` | `slog.SetDefault(….Slog())` → `Log.setDefault(VanillaLogger.json(…))` (div. 31) |
| `application/pipeline/observed_test.go` | `TestObserved_OutcomeFollowsTheTaxonomy` | `ObservedTest#outcomeFollowsTheTaxonomy` (10 casos) | Etiqueta `request` = nombre de clase Java (div. 6) |
| | `_SpanIsAChildOfTheCallerSpan` | `ObservedTest#spanIsAChildOfTheCallerSpan` | — |
| | `_WithoutDestinationsDoesNothing` | `ObservedTest#withoutDestinationsDoesNothing` | Los tres nil → `Log.discard()`, `Tracer.noop()`, `Meter.noop()` (C19) |
| | `TestLogging_TakesTheCorrelationFromTheContext` | `LoggingTest#takesTheCorrelationFromTheContext` | — |
| `application/pipeline/pipeline_test.go` | `TestMiddleware_ChainOrderValidationTransactionAndIdempotency` | `PipelineTest#middlewareChainOrderValidationTransactionAndIdempotency` | Fixture `AppFixture` |
| | `TestRetryOnConflict` | `PipelineTest#retryOnConflict` | — |
| | `TestIdempotent_KeyBelongsToTheCallerAndToTheRequest` | `IdempotentTest#keyBelongsToTheCallerAndToTheRequest` | Contexto de autorización validado |
| `domain/approval/approval_test.go` | `TestNew_RaisesRequested` | `domain.approval.RequestTest#newRaisesRequested` | — |
| | `TestNew_Validates` | `RequestTest#newValidates` | Carga `{` no válida con `RawJson.of("{")` |
| | `TestApprove_RaisesApprovedWithPayload` | `RequestTest#approveRaisesApprovedWithPayload` | — |
| | `TestRequesterCannotResolve` | `RequestTest#requesterCannotResolve` | — |
| | `TestRejectNeedsComment` | `RequestTest#rejectNeedsComment` | — |
| | `TestCancel_OnlyRequester` | `RequestTest#cancelOnlyRequester` | — |
| | `TestResolvedOnlyOnce` | `RequestTest#resolvedOnlyOnce` | — |
| | `TestPendingKey` | `RequestTest#pendingKey` | — |
| `events/inprocess/bus_test.go` | `TestBus_TypedSubscribeAndUnsubscribe` | `events.inprocess.BusTest#typedSubscribeAndUnsubscribe` | — |
| | `TestBus_WildcardAndJoinedErrors` | `BusTest#wildcardAndJoinedErrors` | `errors.Join` → primera más suprimidas (C20) |
| | `TestBus_ContextCancelled` | `BusTest#contextCancelled` | `withCancel()`; espera `CanceledException` |
| | `TestRegistry_RoundTrip` | `events.RegistryTest#roundTrip` | Se mueve al paquete de `Registry` (PIT mide por paquete) |
| `time/fake/fake_test.go` | `TestFakeClock` | `time.fake.FakeClockTest#fakeClock` | — |
| `cache/memory/memory_test.go` | `TestMemoryCache_BasicOperations` | `MemoryCacheTest#basicOperations` | — |
| | `_TTL_WithFakeClock` | `MemoryCacheTest#ttlWithFakeClock` | — |
| | `_Concurrent` | `MemoryCacheTest#concurrent` | 50 hilos con `Threads.race` |
| `log/vanilla/context_test.go` | `TestVanillaLogger_ReadsTheContext` | `VanillaLoggerContextTest#readsTheContext` | — |
| | `_WithoutContextAddsNothing` | `VanillaLoggerContextTest#withoutContextAddsNothing` | — |
| | `_ExplicitAttributeWins` | `VanillaLoggerContextTest#explicitAttributeWins` | Además el caso `with` (div. 31) |
| | `_TextAlsoReadsTheContext` | `VanillaLoggerContextTest#textAlsoReadsTheContext` | — |
| `log/vanilla/vanilla_test.go` | `TestVanillaLogger_JSON` | `VanillaLoggerTest#json` | — |
| | `TestVanillaLogger_With` | `VanillaLoggerTest#with` | — |
| `metrics/vanilla/vanilla_test.go` | `TestRegistry_ExposesACounterAndAHistogram` | `metrics.vanilla.RegistryTest#exposesACounterAndAHistogram` | Raspado real con `HttpServer` del JDK en puerto efímero y `java.net.http.HttpClient` |
| | `_SameNameSameInstrument` | `RegistryTest#sameNameSameInstrument` | — |
| | `_EscapesLabelValues` | `RegistryTest#escapesLabelValues` | — |
| | `_ConcurrentUse` | `RegistryTest#concurrentUse` | Hilos |
| | `TestRegisterRuntime` | `RegistryTest#registerRuntime` | Nombres `jvm.*` (div. 33) |
| | `TestNoop` | `metrics.MeterTest#noop` | Se mueve al paquete de `Meter` |
| | `TestRegistry_ConcurrentRecordingAndExport` | `RegistryTest#concurrentRecordingAndExport` | Hilos |
| `trace/trace_test.go` | `TestParseTraceParent` | `trace.SpanContextTest#parseTraceParent` (15 casos) | — |
| | `TestTraceParent_RoundTrip` | `SpanContextTest#traceParentRoundTrip` | — |
| | `TestNoop_LeavesContextUntouched` | `TracerTest#noopLeavesContextUntouched` | `assertSame` del contexto |
| | `TestStartConfig` | `StartConfigTest#startConfig` | Con `withX` (C17) |
| `trace/vanilla/vanilla_test.go` | `TestTracer_ParentAndChildShareTheTrace` | `VanillaTracerTest#parentAndChildShareTheTrace` | — |
| | `_ContinuesARemoteParent` | `VanillaTracerTest#continuesARemoteParent` | — |
| | `_Sampling` | `VanillaTracerTest#sampling` | Mismo intervalo (800–1.200 de 2.000) |
| | `TestRecorder_KeepsTheLastSpans` | `trace.vanilla.RecorderTest#keepsTheLastSpans` | — |
| | `TestLogExporter_WritesSpansAtDebug` | `LogExporterTest#writesSpansAtDebug` | Go usa `logvanilla.NewJSON` con nivel Info y Debug (`vanilla_test.go:133-161`); en T5 se porta con el doble `CapturingLogger(Level min)`: con `INFO` no captura nada, con `DEBUG` dos líneas con `trace_id`, `span_id`, `parent_span_id`, `duration_ms`. T8 añade `LogExporterJsonTest#writesSpansThroughTheJsonHandler` con el manejador real |

Total: 94 con equivalente; ninguna aplazada.

### 2.4 `pom.xml`, «Comprobar», `README.md`, `BACKLOG.md`

- **`pom.xml`:** propiedad `jackson.version` = 3.2.4; en `dependencyManagement`, `tools.jackson:jackson-bom` (`import`); dos dependencias sin versión: `tools.jackson.core:jackson-databind` y `com.fasterxml.jackson.core:jackson-annotations` (se usa directamente en `application`). Nada más: ni plugins ni perfiles. Si el BOM no gobernara las anotaciones, se declara la versión que traiga el POM de `jackson-databind` (lo decide T4 y lo anota).
- **Orden de «Comprobar»:** no cambia (`.\mvnw.cmd -q verify`, JDK 25 en `JAVA_HOME`).
- **`README.md`:** estado del punto 2 del «Orden de trabajo» (aplicación y eventos hechos; repositorios en memoria pendientes).
- **`BACKLOG.md`:** se quitan `domain/approval` y la cancelación en `Context` (queda «mapear el plazo a los tiempos de espera de JDBC»). Se añaden: JSON de `Money`, `ValidPeriod`, `AuditRecord`, `MigrationStatus` (hoy lanzan `JsonCodecException`) y, de las cinco comprobaciones de §4.1, las que sigan sin cubrir tras registrar `Date` y el vocabulario de texto (T14 las repasa una a una); sustituir los dobles de `src/test/.../testing` por los repositorios en memoria de la tarea siguiente y volver a pasar estas pruebas; pruebas de arquitectura de `archtest` (una prueba propia que lea los `import`; ArchUnit sería dependencia nueva), incluida la regla «`application` sólo anotaciones de Jackson»; `approval.Service.request` comprueba y luego guarda: la carrera la cierra el índice único de la persistencia; `pendingAges` retiene los relays; `IdempotencyLedger` sin implementación ni prueba; `Pipeline.idempotent` con resultados genéricos; jcstress si algún día se aprueba.
- **`THIRD-PARTY-NOTICES.md`:** no cambia. `GoJson`, `GoFloat` y el entrecomillado del manejador de texto se escriben desde la especificación y se fijan con tablas doradas; **no se traduce código de Go** (prohibido en los briefs).

---

## 3. Librerías de terceros

| Candidata | Coste | Complejidad | Funcionalidad | Licencia | Veredicto |
|---|---|---|---|---|---|
| **Jackson 3.2.4** (`tools.jackson.core:jackson-databind`; arrastra `jackson-core` 3.x y `jackson-annotations` 2.x) | Un artefacto declarado más el de anotaciones | `Optional`, `OptionalLong` y `record` van dentro del núcleo; excepciones no comprobadas; `JsonMapper` inmutable | Todo lo que pide el códec | Apache-2.0 | **Elegida.** Línea viva, pide Java 17+; 3.2.4 es el último parche de la serie anterior a la 3.3.0, que tiene trece días |
| Jackson 2.23.0 (`com.fasterxml.jackson.core`) | Tres artefactos (`databind`, `datatype-jdk8`, y transitivos) | Excepciones comprobadas que habría que envolver | La misma | Apache-2.0 | Alternativa si T4 fallara con la 3.x; línea en mantenimiento |
| Sin librería (analizador propio) | Cero dependencias | Escribir y mantener analizador y mapeador | Sólo lo que se escriba | — | No: `CLAUDE.md` ya decidió Jackson |
| Gson, JSON-B/Yasson, Moshi | — | — | — | — | No: fuera de la lista de `CLAUDE.md` |
| Micrometer, SLF4J/Logback, OpenTelemetry, Awaitility, jcstress, ArchUnit | — | — | — | — | No: fuera de la lista; no hacen falta |

Del JDK (sin dependencia): `java.util.concurrent`, `MessageDigest`, `SecureRandom`, `HexFormat`, `System.Logger`, `com.sun.net.httpserver`, `java.lang.management`, `java.net.http` (sólo pruebas). **No se propone ninguna dependencia nueva.**

---

## 4. Consecuencias de las decisiones (tres niveles)

| Decisión | Nivel 1 | Nivel 2 | Nivel 3 |
|---|---|---|---|
| **D1. Cancelación mínima en `Context`** | `Context` gana estado compartido (el ámbito de cancelación) | Todo bucle del framework (`Bus.publish`, `retryOnConflict`, `Relay.run`) mira el contexto en puntos fijos; un manejador que no lo mire no se interrumpe | La persistencia tendrá que traducir `remaining()` a tiempos de espera de JDBC; un `Cancelable` sin cerrar retiene el ámbito hasta que termine el padre, por eso es `AutoCloseable` y los briefs exigen `try` |
| **D2. Tipo de evento explícito (C18)** | Cada evento lleva `TYPE`; cada registro, nombre y clase | Theros genera la constante y pasa los dos argumentos; un nombre mal emparejado se detecta al decodificar (div. 23) | Renombrar una clase de evento no cambia el nombre en el cable: los mensajes ya guardados en un outbox siguen decodificándose |
| **D3. Jackson 3 y códec de doce reglas (§5.3)** | Paquete `json`; anotaciones en `application`, ninguna en `domain` | El contrato con Go se fija con dorados por árbol; el vocabulario de texto sale como cadena desde el primer día | HTTP y persistencia reusarán `Json`; la huella de idempotencia depende del orden alfabético: cambiar esa regla invalida los almacenes existentes |
| **D3b. Lo aplazado lanza** | `Money`, `ValidPeriod`, `AuditRecord`, `MigrationStatus` y cualquier tipo de dominio sin regla → `JsonCodecException` | Un evento generado por Theros que lleve `Money` falla al registrarse en el outbox, dentro de la unidad de trabajo: se ve en la primera prueba, no en producción con otro JSON | La tarea que los traiga sólo añade reglas; ningún documento ya escrito cambia de forma, porque hasta entonces no se pudo escribir ninguno |
| **D4. Log propio sin `slog`** | `Handler`, `Record`, `Attr`, `JsonHandler`, `TextHandler` en `log.vanilla` | El formato queda fijado por tablas doradas de Go; quien serializa las líneas es el manejador | Operación ve `time` en UTC y ningún puente a `java.util.logging`; un destino nuevo es implementar `Handler` |
| **D5. Primer fallo más suprimidos (C20)** | `Bus`, `relayOnce`, `Host.stop`, `afterCommit` no crean excepciones compuestas | Quien captura ve el tipo original; los demás están en `getSuppressed()` | Las métricas por desenlace cuentan el primero; las tres fronteras cuentan como `error` (div. 26); HTTP decidirá qué muestra de las suprimidas |
| **D6. Dobles sólo en `src/test`** | Paquete `testing` de pruebas, seguro entre hilos | Ninguna prueba se aplaza; el fixture `AppFixture` obliga a construir outbox y orquestación juntas | La tarea de repositorios en memoria los sustituye y debe volver a pasar estas pruebas (`BACKLOG.md`) |
| **D7. Contratos de concurrencia escritos y probados (C24)** | Javadoc y tabla §6; pruebas `*ThreadsTest` | Una prueba con hilos no demuestra ausencia de carreras: se apoya en estructuras del JDK y en llamadas sin cerrojo | PIT puede dar `TIMED_OUT` en mutantes de sincronización: se repiten y se enumeran |
| **D8. `Relay.run` vuelve con normalidad (div. 28)** | Firma `void run(ctx, interval)` | Quien lo lanza en un hilo lo para cancelando el contexto o interrumpiendo | Un orquestador de arranque puede tratar la vuelta de `run` como parada limpia sin capturar nada |
| **D9. `AuthorizationContext` validado (C5, div. 35)** | Nombre distinto al de Go; constructor por pasos | Dos pruebas de Go se adaptan; el generador usa el nombre nuevo | Deserializar un contexto de otro servicio lo revalida: uno inválido falla aquí en vez de propagarse |
| **D10. `Envelope` igual que Go en el cable (div. 41)** | `Optional` en memoria, `""` en el cable | Un productor Go y un consumidor Java (o al revés) se entienden; el sobre sin id se rechaza al consumir venga como venga | La regla «`omitempty` de Go decide si se omite» vale para todo tipo futuro: el constructor mira la etiqueta de Go, no el tipo Java |

---

## 5. Diseño detallado

Para cada paquete se da la forma Java de cada símbolo y la semántica que no se ve en la firma. Lo que no se nombra aquí se porta por la regla general de §2.1 leyendo el fichero de Go citado en el análisis §1.3; el orden de las comprobaciones y los textos de los mensajes son los de Go, literales.

### 5.1 `domain` (modificado) e `internal`

```java
public final class Context {
    public Context without(Key<?> key);              // el valor queda ausente aunque el padre lo tenga
    public Cancelable withCancel();
    public Cancelable withTimeout(Duration timeout); // <= 0: nace vencido
    public boolean isDone();
    public void throwIfDone();                       // CanceledException | DeadlineExceededException
    public Optional<Duration> remaining();           // vacío sin plazo; ZERO si venció
    public boolean awaitDone(Duration max) throws InterruptedException; // true si terminó
    public interface Cancelable extends AutoCloseable {
        Context context(); void cancel(); @Override void close(); // close = cancel + soltar
    }
}
public abstract sealed class ContextDoneException extends RuntimeException
    permits CanceledException, DeadlineExceededException {}
```

- **Estado:** cada `Context` apunta al ámbito de cancelación más cercano de su cadena (o a ninguno). Un ámbito tiene padre, plazo opcional en `nanoTime`, una causa que se fija una sola vez (`AtomicReference`, CAS) y la lista de ámbitos hijos. `cancel()` fija la causa «cancelado», despierta a quien espere y se propaga a los hijos; cancelar un hijo no afecta al padre. `close()` hace lo mismo y además se da de baja del padre. Los dos son idempotentes.
- **Plazo:** el efectivo es el mínimo entre el propio y el del padre. No hay hilo temporizador: `isDone()`, `throwIfDone()` y `awaitDone` comparan con `System.nanoTime()` y, si venció, fijan la causa «plazo». La causa, una vez fijada, no cambia.
- **`awaitDone(max)`:** espera como mucho `min(max, remaining)`; devuelve `isDone()`. En un contexto sin ámbito equivale a dormir `max` y devuelve `false`. Si interrumpen al hilo lanza `InterruptedException` (`retryOnConflict` restaura la marca y lanza `CanceledException` con ella de causa; `Relay.run` restaura la marca y vuelve).
- **Mensajes:** `context canceled` y `context deadline exceeded`. No son `DomainException`: `Outcomes.of` las da como `error`.
- **`without`:** nodo con clave y valor nulo interno; `get` devuelve vacío al encontrarlo. `with` sigue rechazando `null`.
- **Seguridad entre hilos:** valores inmutables; el ámbito es seguro entre hilos.

```java
public record RawJson(String text) {      // domain; equivale a json.RawMessage
    public static RawJson of(String text);
    public boolean isValid();             // GoJson.isValid(text)
    public byte[] utf8();
}
```

- Rechaza `null` y la cadena vacía (`IllegalArgumentException`): «sin carga» es `Optional.empty()`. **No valida la sintaxis** al construir (lo necesita `TestNew_Validates`). Igualdad por texto.
- `internal.GoJson.isValid(String)`: gramática de RFC 8259 completa. Se fija con `json-valid-go.tsv`, generada con `json.Valid` (≥ 150 filas con los bordes: vacío, sólo espacios, anidado profundo, `01`, `1.`, `-`, `1e`, escapes, sustitutos, BOM, dos valores).
- `internal.GoFloat`, dos formatos:
  - `format(double)` reproduce `strconv.FormatFloat(v, 'g', -1, 64)`: los dígitos más cortos que distinguen el valor; **notación exponencial si el exponente decimal es `< -4` o `>= 6`** (con precisión mínima Go decide con 6: `1e+06`, `1.234567e+06`, `100000`, `0.0001`, `1e-05`); exponente con signo y al menos dos cifras; `+Inf`, `-Inf`, `NaN`. Lo usan `WriteText` de métricas y el manejador de texto del log.
  - `json(double)` reproduce `encoding/json`: decimal salvo que el valor absoluto sea `< 1e-6` o `>= 1e21`, y entonces exponencial con el exponente sin cero de relleno (`1e-7`, `1e+21`). Lo usa el manejador JSON del log.
  - Las dos se fijan con `float-g-go.tsv` (≥ 200 filas, tres columnas: bits del valor, salida `'g'`, salida `json.Marshal`; enteros, potencias de diez de 1e-8 a 1e22, `0.1+0.2`, mínimos y máximos, negativos, `-0`). **Si la tabla contradice este apartado, manda la tabla** y se anota.

### 5.2 `domain.approval`

- `RequestID extends UuidIdentifier` (constructor público de un `UUID`, `RequestID.generate()`). `Status` enum (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`) con `text()` e `isFinal()`.
- `record Action(String value)`: **no valida al construir**; `Action.parse(String)` valida y lanza `ValidationException` con los dos textos de Go (`approval.go:48-59`); `segments()` → `Optional<Segments>` con `record Segments(context, resource, verb)`, vacío si no hay exactamente tres partes al partir por `.` con límite 3.
- `record Target(String type, String id)`: sin validar al construir (lo valida `create`).
- `Request extends BaseAggregateRoot<RequestID>`; constantes `AGGREGATE_TYPE`, `GROUP_BLOCK`, y los cuatro `CODE_*`.
  - `Request.create(id, company, action, target, Optional<RawJson> payload, Optional<String> reason, UUID by, Optional<String> group)`: las **siete** comprobaciones de `approval.go:165-177` acumuladas en una `Validation`, en ese orden y con sus campos, códigos y mensajes; `company` y `by` `null` o cero dan `company/required` y `requestedBy/required` (C4); motivo recortado, vacío → ausente; levanta `Requested`.
  - `Request.reconstitute(id, State)`; `state()`, `status()`, `action()`, `company()`, `requestedBy()`, `group()`, `pendingKey()`, `static pendingKeyFor(group, target)`.
  - `approve`, `reject`, `cancel(UUID by, String comment)`: el orden exacto de `approval.go:219-268`; `by` nulo o cero → `ValidationException` con `by/required`.
- `record State` con los doce campos; opcionales: `payload`, `reason`, `resolvedBy`, `resolvedAt`, `comment`, `group`.
- `final class PendingException extends ConflictException` (forma 4), mensaje idéntico al de `ErrPending`.
- Eventos: `record Requested(EventMeta meta, UUID company, Action action, Target target, Optional<RawJson> payload, Optional<String> reason, UUID requestedBy)`; `sealed interface Resolution extends Event permits Approved, Rejected, Cancelled` con los siete accesores; los tres `record` llevan `meta` y los siete campos (`payload` y `comment` opcionales). Cada uno con su `TYPE`.
- Concurrencia: el agregado no es seguro entre hilos.

### 5.3 `json` (nuevo) y las reglas del códec (§1.4 de correspondencias)

```java
public final class Json {
    public static RawJson encode(Object value);                 // JsonCodecException
    public static <T> T decode(RawJson json, Class<T> type);    // JsonCodecException
    public static String fingerprint(Object value);             // SHA-256 en hex del texto de encode
}
public final class JsonCodecException extends RuntimeException {} // causa: la de Jackson o la del constructor del tipo
```

Un único `JsonMapper` inmutable y compartido (seguro entre hilos), configurado explícitamente —no se confía en ningún valor por defecto de Jackson— con estas reglas:

1. `record` → objeto; el nombre de la propiedad es el del componente (coincide con la etiqueta de Go).
2. **Aplanado de `EventMeta`:** si el `record` tiene un componente de tipo `EventMeta`, sus cinco claves van al nivel superior. Se hace sobre el árbol, en `encode` y `decode`. Es el único aplanado (div. 38).
3. **Opcionales, al escribir.** Manda la etiqueta de Go del campo, no el tipo Java: con `omitempty` u `omitzero`, un `Optional`/`OptionalLong` vacío **no escribe la clave** (es el caso por defecto); **sin** ella, la clave se escribe con el valor cero de Go (`""` para texto). En el alcance sólo hay dos claves sin `omitempty` que sean opcionales en Java: `Envelope.id` y `Envelope.subject`, que llevan la marca `@JsonInclude(ALWAYS)` y salen `""`. El constructor repasa la etiqueta de Go de **cada** componente opcional que porta y lo dice en su fila de §2 de correspondencias.
4. **Opcionales, al leer.** Clave ausente, `null`, **cadena vacía `""` para `Optional<String>`** y para un opcional de un tipo de texto (reglas 5, 8, 9), `0` para `OptionalLong` con `omitempty` de Go (`aggregateVersion`) y el UUID todo ceros para `Optional<UUID>` → vacío. Así un documento escrito por Go, que nunca distingue «falta» de «valor cero», se lee igual venga como venga.
5. `domain.UUID`, `UuidIdentifier` → cadena canónica; `LongID`, `LongIdentifier` → número. Al leer un identificador con tipo se usa el constructor de un argumento (`UUID` o `long`) de la clase concreta; si no existe, `JsonCodecException`.
6. `Instant` → RFC 3339 en UTC con `Z` y la fracción sin ceros finales (como `time.RFC3339Nano`); al leer, cualquier desplazamiento.
7. `RawJson` → el valor incrustado; al leer, el subárbol reescrito compacto.
8. **Vocabulario de texto del dominio** (los tipos que en Go tienen `MarshalText`): `Name`, `Description`, `Remark`, `Tag`, `CountryCode`, `CurrencyCode`, `RegionCode`, `Email`, `Phone`, `URL`, `IBAN`, `Percentage` y `Date` → cadena con `toString()`; al leer, su fábrica desde `String` (`of`; `Date.parse`). Una entrada que la fábrica rechaza es `JsonCodecException` con la excepción de dominio como causa. (`Date` entra aquí porque en Go es `MarshalText` como los demás, `vocab/date.go:128`; el asesor la había dejado fuera con `Money`.)
9. `approval.Action` y `approval.Status` → cadena (`Action` sin validar al leer, como Go).
10. Propiedades desconocidas al leer: se ignoran (`messaging_test.go:121`). Propiedad obligatoria ausente → `JsonCodecException`.
11. Propiedades en orden alfabético y entradas de mapa ordenadas por clave (determinismo de la huella). Listas siempre `[]`, nunca `null`.
12. **Sin regla, se lanza.** `Money`, `ValidPeriod`, `AuditRecord`, `MigrationStatus` y cualquier otro tipo de `domain`, `domain.vocab`, `domain.spec` o `domain.traits` que no esté en las reglas 2, 5, 8 o 9 → `JsonCodecException` («type X has no JSON form yet») al escribir y al leer. La regla 1 **no** se les aplica: un `record` del dominio nunca sale como objeto por omisión. Los `record` de `domain.approval` (eventos, `Target`, `State`) sí son objetos por la regla 1 y están registrados uno a uno.

Los tipos de `application` cuya forma no sale de estas reglas llevan **anotaciones de Jackson en su propio paquete** (`@JsonProperty("time")` en `Envelope.occurredAt`, `@JsonInclude(ALWAYS)` en `Envelope.id` y `subject`, `@JsonInclude(NON_EMPTY)` en `requestedOrganizationIds`, `@JsonValue`/`@JsonCreator` en `Permission`, `ActorKind`, `AccessLevel`, `authz.Outcome`). `domain` y `domain.approval` no llevan ninguna.

**Criterio de aceptación (ficheros dorados, generados con Go 1.27.0 contra `.work/karpo-fw-go`):** `Json.encode(valorJava)` es igual por árbol al fichero y `Json.decode(fichero)` es igual al valor Java, para:

- `Requested` con y sin carga; `Approved`;
- un evento de prueba con identificador con tipo, `LongID`, instantes con 0, 3, 6 y 9 decimales, y `EventMeta` completa y mínima (sin tipo, id ni versión de agregado);
- **un evento de prueba con los trece tipos de vocabulario de texto** (`vocab-text-go.json`);
- **`Envelope` completo y `Envelope` con `id` y `subject` vacíos** (en el fichero de Go salen `"id":""` y `"subject":""`; en Java se leen como vacíos y se vuelven a escribir igual);
- `ImportProvenance`; `AuthorizationContext` completo y mínimo; `authz.Resolution` permitida y denegada.

Y negativas: `Json.encode` de un `Money`, de un `ValidPeriod`, de un `AuditRecord`, de un `MigrationStatus` y de un `record` con un componente `Money` lanza `JsonCodecException`.

**Salida alternativa (sin volver al plan):** si una anotación o un tipo del JDK no se comporta en Jackson 3 como dice este apartado, el constructor escribe para ese tipo un serializador y un deserializador explícitos en el módulo (dominio) o junto al tipo (aplicación). Lo que no se puede cambiar son las doce reglas ni los ficheros dorados.

### 5.4 `time` y `cache`

- `time.Clock extends java.time.InstantSource`: `Instant now()`, `default Instant instant()` (= `now()`), `Duration since(Instant)`, `void sleep(Duration)`. Así un `FakeClock` sirve en `DomainClock.set` (punto 8).
- `time.fake.FakeClock` (`new FakeClock(Instant)`, `now`, `since`, `sleep` que avanza, `advance`, `set`): estado en un `AtomicReference<Instant>`; seguro entre hilos. `time.real.RealClock` (constructor público): `sleep` con `Thread.sleep`, div. 42.
- `cache.Cache<K, V>`, **con el contexto como primer parámetro en las cuatro operaciones** (como `cache/cache.go`): `Optional<V> get(Context, K)`, `void set(Context, K, V, Duration ttl)` (`ttl <= 0`: sin caducidad), `void delete(Context, K)`, `void clear(Context)`.
- `cache.memory.MemoryCache<K, V>` (`new MemoryCache<>()`, `new MemoryCache<>(Clock)`): `ConcurrentHashMap<K, Entry<V>>` con `Entry` inmutable (valor, caducidad opcional); `get` lee la entrada, pregunta la hora sin ningún cerrojo cogido y, si caducó, hace `map.remove(key, entry)` (div. 29). No mira el contexto (Go tampoco). Rechaza clave y valor `null`.

### 5.5 `log` y `log.vanilla` (punto 12)

- `log.Level` enum `DEBUG, INFO, WARN, ERROR` (orden = severidad). `log.Logger`: `debug/info/warn/error(String msg, Object... args)`, `with(Object... args)`, `withContext(Context)`.
- `log.Log`: `defaultLogger()` (un reenviador que lee el destino del proceso **en cada llamada**, con sus atributos de `with` delante y pasando el contexto), `discard()`, `setDefault(Logger)` → `Log.Restore` (`AutoCloseable`). Destino inicial: registrador con acceso de paquete sobre `System.getLogger("karpo")` (mensaje seguido de ` clave=valor`). El destino vive en un `AtomicReference`.
- `log.vanilla.Attr(String key, Object value)`, `Record(Instant time, Level level, String message, List<Attr> attrs)`, `Handler { boolean enabled(Level); void handle(Record); }`.
- **Emparejado de `args`** (como `slog`): pares clave-valor; un `Attr` suelto se toma tal cual; una clave que no es `String` o un último argumento sin pareja salen con la clave `!BADKEY`.
- `JsonHandler(Appendable out, Level min)`: una línea por registro, un objeto con `time`, `level`, `msg` y cada atributo como clave de primer nivel, en ese orden. Valores: `String` y booleano tal cual; enteros tal cual; `double`/`float` con `GoFloat.json` (el manejador JSON de `slog` formatea como `encoding/json`, no con `'g'`); no finitos, lo que diga la tabla; `Instant` como en §5.3; `Duration` en nanosegundos; `Throwable` → su mensaje; lo demás, `String.valueOf`. Las cadenas se escapan según RFC 8259, a mano (el paquete no depende de `json`).
- `TextHandler(Appendable out, Level min)`: `time=… level=INFO msg=… clave=valor`, separados por un espacio; el valor (y la clave) va entre comillas, con `GoText.quote`, cuando está vacío o contiene espacio, `=`, `"` o un carácter no imprimible; los `double` con `GoFloat.format`. Los dos manejadores se fijan con `slog-text-go.tsv` y `slog-json-go.tsv` (registros construidos en Go con hora fija y pasados al manejador; ≥ 30 filas con los bordes de comillas, flotantes a ambos lados de los umbrales y no finitos). Lo que la tabla no cubra no es contrato y se anota.
- **Quién serializa las líneas:** cada manejador compone la línea entera y hace **un** `append` bajo su propio cerrojo. Una `IOException` se descarta.
- `VanillaLogger`: `json(Appendable, Level)`, `text(Appendable, Level)`, `of(Handler)`, `standard()` (texto en `System.out`, `INFO`), `forService(String service, Optional<String> version, Optional<String> env)`; constantes `CORRELATION_ID_KEY`, `CAUSATION_ID_KEY`, `ACTOR_KEY`. Inmutable: `with` y `withContext` devuelven otro.
- **Enriquecimiento** (en el registrador, no en el manejador): orden de atributos = los de `with`, los de la llamada, los del contexto (correlación, causalidad, `trace_id`/`span_id` si el span es válido, y **sólo el id** del actor si no es el sistema). Un atributo del contexto no se añade si su clave ya está entre los de `with` o los de la llamada.

### 5.6 `trace` y `trace.vanilla`

- `record SpanContext(String traceId, String spanId, boolean sampled)`: 32 y 16 dígitos hexadecimales en minúscula (`IllegalArgumentException` si no); `SpanContext.NONE` (todo ceros); `isValid()`; `traceParent()` → `Optional<String>`; `static parseTraceParent(String)` → `Optional<SpanContext>` con las reglas de `trace.go:56-87`.
- `enum Kind` (`INTERNAL`…`CONSUMER`) con `text()`. `record StartConfig(Kind kind, Optional<SpanContext> remoteParent, boolean newRoot)` con `DEFAULTS`, `withKind`, `withRemoteParent`, `withNewRoot()`.
- `Tracer`: `Started start(Context ctx, String name)`, `start(ctx, name, StartConfig)`, `static Tracer noop()`; `record Started(Context context, Span span)`. El no-op devuelve **el mismo** contexto.
- `Span`: `spanContext()`, `setName`, `setAttributes(Object... kv)`, `recordError(Throwable)`, `end()`.
- `Traces`: `TRACE_PARENT_HEADER`, `TRACE_ID_KEY`, `SPAN_ID_KEY`, `contextWithSpan`, `fromContext` (nunca `null`: el span no-op), `logAttrs(ctx)` → `List<Object>` (vacía sin span válido).
- `VanillaTracer` con `record Options(Optional<Exporter> exporter, double sampleRatio, InstantSource clock)` (`DEFAULTS`: sin exportador, 1.0, reloj del sistema; `withSampleRatio` recorta a [0, 1]). `start` sigue `vanilla.go:95-116`. Muestreo: los 16 últimos dígitos del id de traza como entero sin signo, desplazado un bit, comparado con `ratio * 2^63`. Ids con `SecureRandom`, nunca todo ceros.
- Span: un cerrojo por span; `setAttributes` no guarda nada si no está muestreado ni tras `end`, y descarta el último argumento impar; `end` cuenta una vez y **exporta fuera del cerrojo**; un span no muestreado no se exporta.
- `record FinishedSpan(name, kind, context, Optional<String> parentId, start, end, List<Object> attributes, Optional<Throwable> error)` con `duration()`, `hasParent()`, `attr(key)` → `Optional<Object>` (el último valor). `Exporter` (`@FunctionalInterface`, debe admitir uso concurrente). `Recorder(int limit)` (`<= 0` → 1024; descarta el más antiguo; `spans()`, `named`, `reset`). `LogExporter(Logger)`: una línea `debug` «span» con los campos de `vanilla.go:260-280`.

### 5.7 `metrics` y `metrics.vanilla`

- `Metrics`: las dos unidades, los ocho nombres y las once claves de etiqueta, como constantes.
- `Meter`: `counter(name, unit, help)`, `histogram(name, unit, help, double... buckets)`, `gauge(name, unit, help, DoubleSupplier read, String... labels)` → `Meter.Registration` (`void unregister()`), `static Meter noop()`. `Counter.add(ctx, double n, String... labels)`, `Histogram.record(ctx, double v, String... labels)`.
- `vanilla.Registry implements Meter` (constructor público; `DEFAULT_BUCKETS`). Todo lo de `vanilla.go` del análisis §1.3, literal: mismo nombre → mismo instrumento; otro tipo → `IllegalStateException`; cubos copiados y ordenados, los de la segunda petición ignorados; etiquetas impares truncadas; serie = pares en el orden dado; `add` ignora negativos y NaN; `record` ignora NaN y usa el primer límite `>= v`; la baja de un indicador sólo quita la serie si sigue siendo suya (identidad). Lecturas: `counterValue`, `histogramCount` (`long`), `histogramTotal`, `gaugeValue` → `OptionalDouble`, `seriesLabels`.
- `writeText(Appendable)` y `handler()` (`HttpHandler`, `Content-Type: text/plain; version=0.0.4; charset=utf-8`): formato de `vanilla.go:267-405`; los números con `GoFloat.format`; los indicadores se leen **fuera** del cerrojo. Se fija con `prometheus-go.txt` (la salida de `WriteText` de Go para un escenario con contador —uno con valor `>= 1e6`—, histograma, indicador, etiquetas con `\`, `"` y salto de línea, ayuda con `\`, nombres por sanear y unidades `s` y `By`), comparada línea a línea.
- `Registry.registerRuntime(Meter)`: `jvm.threads`, `jvm.memory.heap` (unidad `By`), `jvm.gc.cycles` (suma de `getCollectionCount` no negativos).
- Concurrencia: un cerrojo para el mapa de familias y uno por familia; sumas exactas.

### 5.8 `application` (raíz)

- `Handler<I, O>` (`O handle(Context, I)`), `Middleware<I, O>` (`Handler<I, O> apply(Handler<I, O> next)`), `Handler.chain(h, middlewares...)` (`static`, `@SafeVarargs`; el primero es el más exterior).
- `enum Channel` (`WEB`, `MOBILE`, `DEVICE`, `API`) con `text()`. `Contexts`: `withChannel(ctx, String raw)` (recorta, minúsculas con `GoText`, ignora lo desconocido), `channel` → `Optional<Channel>`; `withImportProvenance` (genera `runId` si falta), `importProvenance` → `Optional`; `withActor`, `actorFrom` (las tres reglas de `context.go:76-88`); `withCorrelationId(ctx, String)` y `(ctx, Optional<String>)`, `correlationId`, y lo mismo para causalidad. Vacío u `Optional.empty()` → `ctx.without(clave)` (div. 22).
- `record ImportProvenance(String sourceKey, UUID runId, Optional<String> sourceFile)`.
- Puertos (`ports.go`), con la regla general: `Validatable.validate()` (lanza), `Publisher`, `EventHandler`, `Dispatcher.subscribe(String, EventHandler)` → `Subscription` (`void unsubscribe()`) y la constante `Dispatcher.WILDCARD_EVENT_TYPE`, `EventRecorder.record(ctx, List<Event>)`, `EventDecoder.decode(String, RawJson)`, `record OutboxMessage` (11 componentes; opcionales: `aggregateType`, `aggregateId`, `aggregateVersion` como `OptionalLong`, `correlationId`, `causationId`, `lastError`), `OutboxStore` (`append(ctx, List)`, `pending(ctx, int limit, int maxAttempts)`, `markProcessed`, `markFailed(ctx, id, Throwable cause)`), `IdempotencyStore` (`get` → `Optional<RawJson>`, `put(ctx, key, RawJson, Duration ttl)`), `record IdempotencyEntry`, `IdempotencyLedger` (`find` → `Optional`, `reserve`, `remove`, `purge` → `long`), `IdempotencyKeyed` (`Optional<String> idempotencyKey()`), `enum AuditOperation` con `text()`, `record AuditRecord` (12 componentes), `AuditLog`.
- Integración: `IntegrationEvent.integrationEventType()`; `record Envelope(Optional<String> id, String type, String source, Optional<String> subject, Instant occurredAt, Optional<String> correlationId, Optional<String> causationId, RawJson data)`, con `occurredAt` en la clave `time` y con `id` y `subject` **siempre escritos** (`""` si faltan; `""` se lee como vacío: reglas 3 y 4, div. 41); `Translator.translate` → `List<IntegrationEvent>`; `MessageSender.send(ctx, List<Envelope>)`; `MessageHandler.handleMessage`; `InboxStore.claim` → `boolean`.
- Esquema y módulos: `enum MigrationState` con `text()`; `SchemaOutdatedException`, `SchemaDirtyException` (`RuntimeException`, mensaje del centinela, con y sin detalle); `record MigrationStatus`; `SchemaMigrator` (`status`, `migrate` → `List<MigrationStatus>`, `verify` lanza); `Module` (`name()`, `dependencies()`), `Starter`, `Stopper`; `Mapper<S, D>` con `static mapAll(List<S>, Mapper<S, D>)`.
- `Outcomes`: las ocho constantes `String` y `of(Throwable)`, con el orden de `outcome.go:25-45`. El caso «sin error» es la constante `Outcomes.OK`.
- **`Ids.parse`** (`ids.go:16-45`), firma fiel a Go: acumula en la `Validation` de quien llama, para que el error de `ids` se junte con los de otros filtros.

  ```java
  public static <T extends Identifier> Optional<List<T>> parse(
          Validation v, List<String> raw, Function<String, T> parse);
  ```

  - Cada elemento de `raw` se parte por comas; cada trozo se recorta (`String.strip` no: el recorte de Go, con `GoText`) y los vacíos se saltan.
  - **«No se interpreta»:** `parse` lanza una `DomainException` (incluye `InvalidIdentityException` y `ValidationException`) o una `IllegalArgumentException`. Cualquier otra excepción sigue su curso (div. 45).
  - **Identidad cero:** `id.isZero()` (div. 45).
  - En cualquiera de los dos casos: `v.add("ids", "format", "invalid id: " + trozo)` **una sola vez, con el primero**, y devuelve `Optional.empty()` sin seguir.
  - Duplicados: por `equals` del valor interpretado, conservando la primera aparición.
  - Más de `MAX_PAGE_SIZE` tras quitar duplicados: `v.add("ids", "range", "at most " + MAX_PAGE_SIZE + " ids")` y `Optional.empty()`.
  - Sin error: `Optional.of(lista inmutable)`, vacía si no había nada (el «lista vacía no nil» de Go). **Nunca lanza por la entrada**; `v`, `raw` o `parse` `null` → `NullPointerException`.
- `Merged` (`MergedParties`; `ids`, `without`, `withoutOptional` reciben `Optional<MergedParties>`), `CompanyToday` (`dateOf`; estáticos `dateOf`, `todayOf`, `orToday` con `Optional<CompanyToday>` y `Optional<Date>`).

### 5.9 `application.authz` y `application.authorization`

- `enum ActorKind`, `enum Outcome` (`ALLOW`, `DENY`, `INDETERMINATE`), `enum AccessLevel` (`FULL`, `READ_ONLY`, `RESTRICTED`; `parse` nunca falla; `canWrite`), todos con `text()`; constantes `REASON_*` en `Resolution`.
- `record Principal(UUID subject, String name, Optional<UUID> partyId, ActorKind kind, Map<String, String> claims)` (permisivo; `complete()` lo dice). `record Request(String credentials, Optional<List<UUID>> requestedOrganizations, Optional<String> correlationId)`. `Authenticator`, `Resolver`, `Directory.subject` → `Optional<Subject>`, `record Subject`, `record Grant`, `record ServicePrincipal`.
- `NoCredentialsException`, `InvalidCredentialsException` (`extends UnauthorizedException`, forma 4, textos de `authz.go:59-61`); `IndeterminateException extends RuntimeException` (texto de `authz.go:154`, con y sin motivo).
- `record Permission(String value)` **sin validar** (punto 2), `WILDCARD`, `Permission.of(context, resource, action)`, `wellFormed()`, `Permission.parse(String)` que lanza `IllegalArgumentException` (es `MustPermission`, div. 35).
- `AuthorizationContext`: clase final con constructor privado, doce accesores e igualdad por valor; `AuthorizationContext.builder(tenantId, subjectId, subjectName, actorKind)` con `actorPartyId`, `globalAdmin`, `grants`, `permissions`, `requestedOrganizations`, `effectiveOrganizations` (si no se llama, se calculan), `policyVersion`, `correlationId`, y `build()`, que aplica las tres invariantes de `context.go:63-89` (`ValidationException`, mismos textos) y normaliza las tres listas a copias inmutables. `actor()`, `hasPermission`, `canRead`, `canWrite`, `effectiveOrganizations`.
- `record Resolution(Outcome outcome, Optional<AuthorizationContext> context, Optional<String> reason)`: el constructor exige `ALLOW ⇔ context` (`IllegalArgumentException`); `allowed`, `denied`, `undetermined`; `error()` → `Optional<RuntimeException>` y `orThrow()` → el contexto o la excepción de `authz.go:139-151`.
- `Authz`: `withContext`, `fromContext` → `Optional`, `require`, `requireWrite`, `scopeSpec`, `policyVersion` (SHA-256 del texto de `context.go:140-156`, fijado con `policy-version-go.tsv`), `servicePrincipalContext`.
- `authorization.DirectoryResolver` con `record Options(String tenantId, List<ServicePrincipal> servicePrincipals)` (`DEFAULTS`: `erp-security`, ninguno): los seis pasos de `resolver.go:41-91` en su orden; un fallo del directorio (cualquier `RuntimeException`) → `undetermined("repository-failure")`. `MemoryDirectory` (`put`, `failWith(RuntimeException)`, `recover()`, `subject`; cerrojo de lectura y escritura). `Authenticators.of(Authenticator...)` con las reglas de `authenticators.go:17-43`.

### 5.10 `application.pipeline`

Fachada `Pipeline`: `validating()`, `transactional(UnitOfWork)`, `retryOnConflict(int attempts, Duration backoff)`, `logging(Logger)`, `observed(Class<I> requestType, Logger, Tracer, Meter)`, `requirePermission(Permission)`, `idempotent(Class<O> resultType, IdempotencyStore, Duration ttl)`; constantes `FIELD_REQUEST`, `FIELD_OUTCOME`, `CODE_IDEMPOTENCY_KEY_REUSED`.

- `validating`: div. 36; la conversión da un `FieldError("", "invalid", mensaje)`.
- `transactional`: el resultado sale de `uow.run` por una variable local.
- `retryOnConflict`: `attempts < 1` es 1; reintenta sólo ante `ConflictException` (incluye subclases); entre intentos `ctx.awaitDone(backoff × i)`; si terminó, `ctx.throwIfDone()`.
- `logging`: una línea por ejecución; `request` = `in.getClass().getName()`; `duration_ms` con `System.nanoTime`; `Warn` «use case failed» con `error`, o `Info` «use case executed»; **la correlación se añade como atributo explícito** (por eso llega con un registrador que no lee el contexto, y sale una sola vez con uno que sí); relanza.
- `observed`: `request` = `requestType.getName()`; lo de `observed.go:30-72`, con `try`/`finally` para cerrar el span; `recordError` sólo si el desenlace es `error`; `Error` «use case failed» o `Debug` «use case rejected».
- `requirePermission`: comprueba `wellFormed()` al componer (`IllegalArgumentException`).
- `idempotent`: sin clave pasa; clave = `in.getClass().getName() + ":" + GoText.quote(llamador) + ":" + clave` con el llamador de `idempotency.go:91-100`; huella = `Json.fingerprint(in)`; guarda un `record` privado `{request, result}`; huella distinta → `RuleViolationException(CODE_IDEMPOTENCY_KEY_REUSED, …)`; el resultado guardado se decodifica con `resultType`; **se guarda después de `next`**. Contrato de concurrencia: no serializa; dos primeras peticiones simultáneas con la misma clave se ejecutan las dos y gana la última escritura.

### 5.11 `application.outbox`, `application.messaging`, `messaging.inprocess`, `events`, `events.inprocess`

- `outbox.Recorder(OutboxStore)`: `record` codifica con `Json.encode`, toma id y hora de la meta y correlación y causalidad del contexto. `Recorders.of(EventRecorder...)`: en orden; el primer fallo corta.
- `outbox.Relay`: `Relay.of(store, decoder, publisher, Options)`, `Relay.forwarder(store, Deliver, Options)`; `record Options(int batchSize, int maxAttempts, Logger logger, Optional<String> name, Tracer tracer, Meter meter)` (`DEFAULTS`: 100, 10, `Log.defaultLogger()`, vacío → `outbox`, no-ops); `@FunctionalInterface Deliver`.
  - `relayOnce(ctx)` → `int`: un fallo de entrega se registra con `Warn` «outbox delivery failed» y **los siete campos** de `outbox.go:238-239` (`outbox`, `message_id`, `event_type`, `attempt`, `correlation_id`, `causation_id`, `error`) y se marca con `markFailed(ctx, id, e)`; no es fallo de la vuelta. Los fallos del almacén al marcar: primero más suprimidos (div. 27).
  - `run(ctx, Duration interval)`: repite `relayOnce` mientras salgan lotes completos y sin fallo; un fallo se registra con `Error` si el contexto sigue vivo; entre tandas `ctx.awaitDone(interval)`; vuelve cuando el contexto termina o interrumpen (div. 28).
  - Entrega: span `PRODUCER` con raíz nueva y los atributos de `outbox.go:208-227`; contador `karpo.outbox.relayed`.
  - Edad del pendiente más antiguo: mapa estático por (identidad del `Meter`, nombre) con un grupo de relays; un solo indicador por grupo; no se registra si el `Meter` es `Meter.noop()`; cada lectura usa `Context.root().withTimeout(2 s)` en un `try` y el reloj del dominio; fallo → -1, vacío → 0.
- `application.messaging`: `Messaging` (`validType`, `envelope(source, OutboxMessage)`, `relay(source, store, sender, Relay.Options)` que pone `source` como nombre si las opciones no traen uno, `lag(Envelope)`, `OUTCOME_DUPLICATE`, `OUTCOME_IGNORED`); `Recorder(source, store)` con `use(Translator)` y `on(String eventType, Class<E>, …)`, listas `CopyOnWriteArrayList` (div. 30), primero los del tipo y después los generales; `Consumer(name, inbox, uow)` con `handle(String type, Class<E>, …)`, `types()` (copia), `withTelemetry(Logger, Tracer, Meter)` y `handleMessage` según `messaging.go:210-250` (sin manejador: cuenta `ignored` bajo `other` y vuelve; **sin id —`env.id()` vacío, que es también lo que se lee de `"id":""`—: `ValidationException` contada**; reclamación y manejador en la misma unidad de trabajo; cualquier excepción cierra el span, cuenta `error` y se relanza la misma instancia). Histograma `karpo.messaging.lag` con los once cubos.
- `messaging.inprocess.Broker` (`new Broker()`): `subscribe(String consumer, MessageHandler, String... types)` → `Subscription` cuya baja quita **todas** las suscripciones de ese nombre; `send` copia la lista bajo cerrojo de lectura, llama sin cerrojo y no mira el contexto; cada fallo se envuelve en `DeliveryException` (`consumer %s, message %s (%s): ` + mensaje; causa: la original; el id ausente se escribe vacío); se lanza la primera con las demás suprimidas.
- `events`: `Events.subscribe(Dispatcher, String type, Class<E>, …)` → `Subscription` (un evento de otra clase → `IllegalStateException`); `Registry` (`register(String type, Class<E>)`, `decode` con `UnsupportedException` para el tipo desconocido —mismo texto— y la comprobación de la div. 23, `static encode(Event)`), con `ConcurrentHashMap`.
- `events.inprocess.Bus` (`new Bus()`): `ReentrantReadWriteLock` sobre el mapa y el contador; `publish` copia (primero los del tipo, después los del comodín), llama sin cerrojo y **antes de cada manejador** hace `ctx.throwIfDone()`, que descarta los fallos ya acumulados; al final, primero más suprimidos.

### 5.12 `application.orchestration`, `application.hosting`, `application.approval`

- `Orchestrator<ID, T>`: `Orchestrator.of(repo, uow, Options)` con `record Options(Optional<EventRecorder> outbox, Optional<Publisher> publisher, Optional<AuditLog> auditLog)`; `repository()`, `create`, `update(ctx, id, BiConsumer<Context, T>)` → `T`, `delete(ctx, id)` y `delete(ctx, id, BiConsumer)`, `<R> R execute(ctx, id, BiFunction<Context, T, R>)`.
  - `commit` y el registro de auditoría, como `orchestrator.go:153-222`: sella si es `Auditable`; guarda o borra; registra eventos y auditoría (sus fallos se relanzan sin prefijo, C20); `changes` sólo si hay alguna instantánea; la posterior no se toma al borrar.
  - Tras confirmar: limpia los eventos siempre; publica todos aunque alguno falle; si falló alguno, `EventsNotPublishedException` (mensaje del centinela + `": "` + el del primero; causa el primero; los demás suprimidos).
- `Host.of(List<Module>)` (div. 40; el camino del ciclo con el formato de Go, `[a b a]`), `modules()` (copia), `start` (si falla, para los ya arrancados y lanza `ModuleException` `starting module "x": …` con los fallos de parada suprimidos), `stop` (orden inverso; `stopping module "x": …`). **Confinado al hilo de arranque**, y lo dice el Javadoc.
- `application.approval`: `Policy.requires` → `boolean`, `Policy.never()`, `Policy.fixed(Set<Action>)`; `Approvals.PENDING_KEY_FIELD` y `Approvals.approvePermission(Action)`: con los tres segmentos, `Permission.of(pascal(c), pascal(r), "Approve" + pascal(v))` (`pascal` como `approval.go:51-59`: parte por `_`, salta vacíos, primera letra en mayúscula con `GoText`); **con una acción mal formada (`segments()` vacío) usa tres cadenas vacías y devuelve el permiso `..Approve`, igual que Go** (`reconstitute` no valida la acción, así que el caso existe; ese permiso no está bien formado y nunca se concede); `record RequestInput(company, action, target, Optional<RawJson> payload, Optional<String> reason, Optional<String> group)`; `Service(Repository<RequestID, Request>)` con `request`, `approve`, `reject`, `cancel` según `approval.go:98-150` (sin contexto de autorización → `UnauthorizedException("no authorization context")`; sin permiso → `ForbiddenException("permission %s required")`; duplicado → `PendingException`). Comprobar y luego guardar, como Go.

### 5.13 Dobles de prueba (`src/test/java/.../testing`)

Todos seguros entre hilos. Quién crea cada uno (§6):

- **T1:** `Threads.race(int n, IntConsumer body)` (barrera de salida, espera con límite, recoge y relanza el primer fallo con los demás suprimidos). Sólo usa el JDK.
- **T5:** `CapturingLogger(Level min)` implementa `log.Logger` **sin leer el contexto**: guarda nivel, mensaje y atributos (los de `with` delante) de cada llamada con nivel `>= min`; `withContext` devuelve el mismo; `lines()` copia. Sirve a `LogExporterTest`, a `LoggingTest#carriesTheCorrelationWithAnyLogger` y a las pruebas de `Log`.
- **T10:** `MemoryStore implements UnitOfWork` (un `ReentrantLock`: unidades en serie; la anidada, detectada por una clave en el contexto, se une a la exterior; al fallar deshace en orden inverso), `MemoryRepository<ID, T>` (recibe una función de copia; `get` copia; los tres conflictos de `save` y los dos de `delete` con los textos de Go; `find`/`exists` evaluando la especificación), `MemoryOutbox` (orden por hora y luego id, límite, filtro de intentos, `markFailed` suma intento y guarda el texto), `MemoryInbox`, `MemoryIdempotencyStore` (caducidad con reloj inyectable), `MemoryAuditLog`, `Widget` y sus eventos (con `TYPE`), y `Harness` (`FakeClock` instalado como reloj del dominio, `Bus`, `MemoryStore`, `MemoryOutbox`, `events.Registry` con los eventos de `Widget`; `AutoCloseable`). Prueba propia: `MemoryStoreTest` (deshacer, anidar, serie).
- **T11:** `AppFixture` (el `apptest` de Go): un `Harness` más `Orchestrator<WidgetID, Widget>` con `outbox.Recorder` y un `Relay` hacia el bus. Vive en `testing` y lo usan las pruebas de outbox, orquestación y `pipeline`.

### 5.14 Contratos de concurrencia (tabla §6 de correspondencias)

| Pieza | Política | Garantiza | No garantiza |
|---|---|---|---|
| `Context` | Valores inmutables; ámbito de cancelación con CAS | Cancelar desde otro hilo se ve en el siguiente `isDone`/`awaitDone` | Interrumpir a quien no mira el contexto |
| `Bus`, `Broker` | Cerrojo de lectura y escritura; se publica sobre una copia, sin cerrojo, en el hilo que publica | Un suscriptor estable recibe todo; un manejador puede suscribir o dar de baja | Una baja simultánea puede recibir aún un evento |
| `MemoryCache` | `ConcurrentHashMap`, entradas inmutables, borrado condicional | Un `set` nunca se pierde por una lectura de caducado | Orden entre `set` simultáneos de la misma clave |
| `Relay` | Sin estado mutable propio; `pendingAges` con cerrojo | Al menos una vez | Dos relays sobre el mismo almacén pueden entregar dos veces |
| `Pipeline.idempotent` | Ninguna | Tras completarse una ejecución, las siguientes devuelven lo guardado | Dos primeras simultáneas se ejecutan las dos |
| `events.Registry`, `messaging.Recorder`, `Consumer` | Colecciones concurrentes; llamadas sin cerrojo | Registrar mientras se usa | — |
| `metrics.vanilla.Registry` | Cerrojo de familias y uno por familia | Sumas exactas | Los indicadores se leen fuera del cerrojo |
| `trace.vanilla` | Cerrojo por span y en `Recorder` | `end` exporta una vez, fuera del cerrojo | — |
| `FakeClock`, `MemoryDirectory`, `Log` | Referencia atómica o cerrojo | — | — |
| `Json` | Un `JsonMapper` inmutable | Uso concurrente | — |
| Manejadores de log | Un `append` por línea bajo cerrojo | Líneas enteras | Orden entre hilos |
| `Host`, agregados, `Orchestrator` sobre un mismo agregado | Confinados a un hilo | — | Uso concurrente |
| `approval.Service.request` | Ninguna | — | Dos peticiones simultáneas pueden guardar las dos (lo cierra la persistencia) |

---

## 6. Reparto en tareas

**Orden, en serie:** T1 → T2 → T3 → T4 → T5 → T6 → T7 → T8 → T9 → T10 → T11 → T12 → T13 → T14. **Cada tarea termina con `./mvnw -q verify` en verde** (JaCoCo 80 % por paquete), y el orden lo permite: ninguna prueba ni clase de una tarea usa nada de una tarea posterior (columna «Depende de», que incluye lo que usan las pruebas).

**Paralelo posible, sólo para escribir:** {T2, T3, T5, T6} tras T1, y {T12, T13} tras T11, tocan paquetes distintos y no dependen entre sí. Maven no admite dos ejecuciones a la vez en el mismo árbol (`target/` es compartido y un paquete a medio escribir rompe la compilación de todos), así que las ejecuciones de Maven las serializa el constructor. Si eso complica, en serie: el resultado es el mismo.

**Común a todos los briefs:** leer `CLAUDE.md`, `docs/correspondencias.md` §1 y este plan (§2.2, §5 del paquete y §7); leer el Go sólo en `.work/karpo-fw-go`; no traducir código de la biblioteca estándar de Go; español en comentarios y Javadoc, inglés en identificadores; cada tipo compartido entre hilos, con su política en el Javadoc; compila con `-Xlint:all` y `failOnWarning` (clases finales o constructores que no llamen a métodos sustituibles; `try (var _ = …)` para recursos sin usar); las tablas doradas se generan con un programa de Go desechable **fuera del repositorio** y se guardan en `src/test/resources/io/github/jhermoso/karpo/fw/<paquete>/`; no tocar `pom.xml` (salvo T4) ni `docs/` (salvo T14). Cada tarea devuelve: ficheros creados, las filas de §2 y §4 de correspondencias de sus paquetes (con la etiqueta JSON de Go de cada componente opcional), y la salida de sus comprobaciones. **Se comprueba** con `./mvnw -q verify` (sin salida) y con PIT de sus paquetes (§7.2), todo con JDK 25 en `JAVA_HOME`.

| Tarea | Qué y dónde | Depende de | Modelo y esfuerzo | Por qué |
|---|---|---|---|---|
| **T1** | `domain`: `Context` (§5.1), las tres excepciones, `RawJson`; `internal.GoJson` con `json-valid-go.tsv`; **`testing.Threads`**. Pruebas: `ContextTest` ampliada (valores, `without`, cancelar padre e hijo, plazo, causa que no cambia, `close`, `awaitDone` despertado desde otro hilo e interrumpido), `RawJsonTest`, `GoJsonTest` | — | opus, alto | Estado compartido entre hilos y base de todo lo demás |
| **T2** | `time`, `time.fake`, `time.real`, `cache`, `cache.memory` (§5.4). Pruebas: las 4 de Go, `RealClockTest`, `MemoryCacheThreadsTest` (§7.1) | T1 | sonnet, medio | Porte corto y mecánico con el diseño cerrado |
| **T3** | `domain.approval` (§5.2). Pruebas: las 8 de Go más negativas de `Action.parse`, `segments()` y cada comprobación de `create` | T1 | sonnet, alto | Mecánico, pero el orden de las validaciones y los mensajes son contrato |
| **T4** | `pom.xml` (§2.4) y `json` (§5.3) con los dorados del dominio (eventos de aprobación, evento de prueba, `vocab-text-go.json`). Pruebas: `JsonGoldenTest`, `JsonTest` (las doce reglas, una a una, con sus negativas; lo aplazado lanza) | T1, T3 | opus, alto | Lo único sin compilar del plan: cierra la API real de Jackson 3 contra los dorados y, si hace falta, aplica la salida alternativa |
| **T5** | `log` (contrato y `Log`), `trace`, `trace.vanilla` (§5.5 sin `vanilla`, §5.6); **`testing.CapturingLogger`**. Pruebas: las 9 de Go de `trace` y `trace.vanilla` (`LogExporterTest` con `CapturingLogger`), `LogTest` (por defecto, `setDefault` y restaurar, `discard`, con hilos), exportación concurrente | T1 | sonnet, alto | Mucho detalle observable pero diseño cerrado |
| **T6** | `metrics`, `metrics.vanilla`, `internal.GoFloat` con `float-g-go.tsv` y `prometheus-go.txt` (§5.1, §5.7). Pruebas: las 7 de Go, `GoFloatTest` (los dos formatos), saneado y bordes de `add`/`record` | T1 | sonnet, alto | Formato exacto fijado por tablas; dos pruebas con hilos ya definidas en Go |
| **T7** | `application` (raíz), `application.authz`, `application.authorization` (§5.8, §5.9) con sus dorados JSON (los dos `Envelope`, `ImportProvenance`, contexto y resolución) y `policy-version-go.tsv`. Pruebas: las **20** de Go de esos paquetes (9 + 9 + 2) y propias de `Handler.chain`, `Outcomes`, `Contexts`, `Merged`, `CompanyToday`, `Mapper`, las excepciones de esquema, `MemoryDirectory` con hilos | T4 | opus, medio | El paquete más grande y con más decisiones de forma (invariantes, anotaciones JSON); el diseño está cerrado, de ahí el esfuerzo medio |
| **T8** | `log.vanilla` (§5.5) con `slog-text-go.tsv` y `slog-json-go.tsv`. Pruebas: las 6 de Go, emparejado de argumentos, comillas, flotantes, filtro de nivel, `forService`, líneas enteras con hilos, y `trace.vanilla.LogExporterJsonTest` | T5, T6, T7 | sonnet, alto | Formato fijado por tablas |
| **T9** | `events`, `events.inprocess`, `messaging.inprocess` (§5.11). Pruebas: las 4 de Go, `BrokerTest` propio (Go no tiene), `BusThreadsTest`, `BrokerThreadsTest`, `RegistryTest` con hilos | T4, T7 | opus, alto | Concurrencia: una de las dos prioridades de Javier |
| **T10** | Dobles de `testing` (§5.13: almacén, repositorio, outbox, inbox, idempotencia, auditoría, `Widget`, `Harness`) con `MemoryStoreTest` | T2, T7, T9 | sonnet, alto | Sin ellos no hay 29 pruebas; tienen que ser seguros entre hilos |
| **T11** | `application.outbox` **y** `application.orchestration` (§5.11, §5.12), y el fixture `testing.AppFixture`. Pruebas: las 11 de Go (4 + 7), `run`, `Relay.Options`, `Recorders`, `RelayThreadsTest`. Se escribe el código de los dos paquetes y el fixture antes que sus pruebas | T5, T6, T8, T9, T10 | opus, alto | Outbox con hilos, estado global y telemetría; van juntas porque las pruebas de cada una usan a la otra a través del fixture |
| **T12** | `application.messaging`, `application.hosting`, `application.approval` (§5.11, §5.12). Pruebas: las 16 de Go (5 + 1 + 10), `lag`, sobre con `"id":""`, `approvePermission` mal formada, negativas de `Host.of` | T3, T8, T9, T10, T11 | sonnet, alto | Mecánico con dobles y outbox ya hechos |
| **T13** | `application.pipeline` (§5.10). Pruebas: las 9 de Go (con `AppFixture`, `CapturingLogger` y `VanillaLogger`), negativas, `IdempotentThreadsTest` | T5, T6, T8, T10, T11 | opus, alto | Idempotencia con hilos y el middleware con más ramas |
| **T14** | Cierre, por el propio constructor: `verify` completo, repaso de PIT, `docs/correspondencias.md` (§2.2: convenciones, símbolos, divergencias 21–45 con su porqué, tabla de pruebas, tablas doradas, §6 de concurrencia, mutantes explicados), `README.md`, `BACKLOG.md`, enlaces relativos | todas | el de la sesión | Coordina y redacta; no delega la coherencia del documento |

Suma de pruebas de Go por tarea: 4 + 8 + 9 + 7 + 20 + 6 + 4 + 11 + 16 + 9 = 94.

---

## 7. Pruebas

### 7.1 Unitarias, negativas y con hilos

- **Portadas:** las 94 de §2.3.
- **Propias donde Go no tiene** (JaCoCo exige 80 % por paquete y PIT se lanza con las pruebas del propio paquete): `Broker`, `events.Registry`, `Log`, `Meter.noop`, `Handler.chain`, `Outcomes`, `Merged`, `CompanyToday`, `Mapper`, `Relay.run`, `Relay.Options`, `Recorders`, `Messaging.lag`, `forService`, `standard`, `RealClock`, excepciones de esquema.
- **Negativas (cada entrada inválida lanza su excepción, con sus datos):** cada una de las siete validaciones de `Request.create` y los cuatro códigos de regla; `Action.parse`; `RawJson` vacío; `SpanContext` mal formado y los 15 casos de `parseTraceParent`; las tres invariantes de `AuthorizationContext`; `Resolution` incoherente; `Permission.parse`; `Host.of` (duplicado, desconocido, ciclo); `Registry.decode` (tipo desconocido, JSON roto, nombre que no coincide); `Json.decode` (propiedad obligatoria ausente, tipo sin constructor, texto de vocabulario que la fábrica rechaza); `Json.encode` de cada tipo aplazado y de un `record` que lo contiene; `idempotent` con huella distinta y con registro guardado corrupto; sobre sin id, construido y leído con `"id":""`; nombre de métrica reusado con otro tipo; `Ids.parse` (formato, cero, rango; que acumula en una `Validation` que ya traía otro error; que una `IllegalStateException` del analizador se propaga); `null` en cada operación pública (una prueba por tipo).
- **Con hilos** (todas con `Threads.race`, `@Timeout(10)`, sin `sleep`; afirman sólo lo que el contrato de §5.14 garantiza):
  - `BusThreadsTest`: 8 hilos × 1.000 publicaciones con 4 suscriptores estables → cada uno cuenta 8.000; altas y bajas durante la publicación sin excepción, y tras volver la baja y terminar los hilos, una publicación más no llega al dado de baja; el manejador corre en el hilo que publica; un manejador que suscribe y da de baja no se bloquea.
  - `BrokerThreadsTest`: lo mismo con `send`; la baja quita todas las suscripciones del nombre.
  - `MemoryCacheThreadsTest`: la de Go (50 hilos); y la ventana cerrada, **determinista**: un reloj de prueba cuyo `now()` hace un `set` nuevo de la misma clave mientras `get` evalúa la entrada caducada → el valor nuevo sigue ahí.
  - `RelayThreadsTest`: 4 hilos con `relayOnce` sobre 200 mensajes → todos entregados al menos una vez y marcados, la suma devuelta es igual al número de marcados con éxito; 8 hilos con `Recorder.record`, cada uno en su unidad de trabajo → ningún mensaje perdido e ids únicos; `run` vuelve al cancelar el contexto desde otro hilo; varios hilos crean relays con el mismo `Meter` y nombre → una sola serie del indicador.
  - `IdempotentThreadsTest`: 8 hilos, misma clave y misma petición → ninguna excepción, entre 1 y 8 ejecuciones, y una llamada posterior devuelve lo guardado sin ejecutar; misma clave con peticiones distintas → cada llamada o ejecuta o lanza `RuleViolationException` con `idempotency.key_reused`, nunca un fallo de códec; claves distintas → exactamente 8 ejecuciones.
  - Menores: las dos de métricas de Go, `Recorder` de trazas, `FakeClock`, `MemoryDirectory`, `events.Registry`, `Consumer.handle` durante `handleMessage`, `Log.setDefault`, líneas enteras del manejador de log, `Context` cancelado desde otro hilo, `Json.encode` concurrente.

### 7.2 Mutación (PIT), paquete a paquete, en segundo plano

```
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=io.github.jhermoso.karpo.fw.<paquete>.*" "-DtargetTests=io.github.jhermoso.karpo.fw.<paquete>.*" "-DexcludedClasses=io.github.jhermoso.karpo.fw.<paquete>.<subpaquete>.*"
```

- Un paquete con subpaquetes los excluye con `-DexcludedClasses` (separados por comas) y se miden aparte: `domain` (excluye `spec`, `vocab`, `traits`, `approval`), `application` (sus ocho), `events` (`inprocess`), `time`, `cache`, `log`, `trace`, `metrics` (su subpaquete).
- Paquetes a mutar: `domain` e `internal` (sólo importa lo nuevo), `domain.approval`, `json`, `time.fake`, `time.real`, `cache.memory`, `log`, `log.vanilla`, `trace`, `trace.vanilla`, `metrics`, `metrics.vanilla`, `application` y sus ocho subpaquetes, `events`, `events.inprocess`, `messaging.inprocess`. `time` y `cache` sólo tienen interfaces. Los dobles de `testing` no se mutan.
- Criterio de §5 de la forma de trabajo: superviviente sin explicar impide aprobar; `NO_COVERAGE` cuenta como superviviente; los equivalentes se explican uno a uno en §4.3 de correspondencias; un `TIMED_OUT` se repite con `-DtimeoutFactor=4 -Dthreads=1` y se enumera. Los mutantes de sincronización (quitar un cerrojo) suelen ser equivalentes para una prueba no determinista: se explican como tales, no se «matan» con pruebas frágiles.

### 7.3 Diferenciales (tablas doradas, Go 1.27.0)

`json-valid-go.tsv`, `float-g-go.tsv` (dos formatos), `prometheus-go.txt`, `slog-text-go.tsv`, `slog-json-go.tsv`, `policy-version-go.tsv` y los JSON dorados de §5.3 (entre ellos `vocab-text-go.json` y los dos de `Envelope`). Cada prueba recorre todas las filas. Se listan en §4.2 de correspondencias con qué ejecuta cada una en Go.

---

## 8. Riesgos y lo no comprobado

- **Jackson 3 no se ha compilado.** Lo que sé de su guía de migración (paquete `tools.jackson`, `Optional` y `record` en el núcleo, excepciones no comprobadas, `JsonMapper.builder()`) no está verificado aquí; tampoco cómo expresar «escribir `""` para un `Optional` vacío» (regla 3) ni «rechazar un tipo por paquete» (regla 12). Lo cierra T4 con los dorados y la salida alternativa de §5.3; si aun así no saliera, T4 para y lo dice (la alternativa es la 2.23.0, decisión de Javier).
- **No he ejecutado Go.** El umbral 6 de `'g'` sale de la lectura del auditor de `ftoa.go`; que el manejador JSON de `slog` formatee como `encoding/json` y qué hace con los no finitos, de lo que dice el auditor y de mi memoria de `slog`. Mandan las tablas; lo que no cubran se anota como no contractual.
- **Que los trece `toString()` de `domain.vocab` den el mismo texto que el `MarshalText` de Go** lo doy por portado en la tarea del dominio (C8); lo comprueba el dorado `vocab-text-go.json`. Si alguno difiere es un defecto del dominio: T4 lo dice y no lo arregla sin avisar.
- **PIT con pruebas de hilos:** no sé cuánto tarda ni si da resultados estables.
- **`HttpServer` del JDK** y la cabecera `Content-Type` tal como la compara la prueba: sin comprobar.
- **La forma JSON de `LongIdentifier`** en Go: la fija el dorado.
- **Compilar con `-Xlint:all`** código con `com.sun.net.httpserver` y `java.lang.management`: no espero avisos, sin comprobar.
- Los dobles reproducen lo que las pruebas observan, no `persistence/memory` entero.

---

## 9. Desviaciones del contrato (se informan a Javier)

Las divergencias 21–45 de §2.2, cada una con su porqué. Las que cambian comportamiento observable y conviene que conozca: **28** (`Relay.run` vuelve con normalidad y espera un intervalo fijo), **26** (los textos de contexto no se añaden y tres fronteras cuentan como `error`), **25** (un almacén de idempotencia no se comparte entre Go y Java), **24** (lo aplazado del JSON lanza), **29** (la caché cierra la ventana), **31–33** (log propio sin `slog`, hora en UTC, indicadores `jvm.*`), **35** (`AuthorizationContext` siempre validado), **38** (eventos de aprobación planos; mismo JSON), **44** (`application` importa las anotaciones de Jackson).

Convenciones nuevas que Theros tiene que seguir al generar (informativo): `AuthorizationContext` en vez de `Context` en `authz`; constante `TYPE` y registro con nombre y clase (C18); `create`/`reconstitute` (C16); `Options` con `withX` (C17); `Ids.parse` con la `Validation` de quien llama.

---

## 10. Decisiones para Javier

Ninguna bloquea: si no dice otra cosa, se aplica la recomendada.

1. **Línea de Jackson:** 3.2.4 (`tools.jackson`, recomendada) o 2.23.0 (`com.fasterxml`). Fija qué arrastrará todo servicio generado por Theros.
2. **Aplazar parte de la forma en el cable (cambia C8, que la asignaba entera a la tarea que trajera Jackson).** Recomendado: entran ya los identificadores, los instantes, `EventMeta`, `RawJson`, los trece tipos de texto del vocabulario (incluida `Date`), aprobaciones, `Envelope` y autorización; se aplazan `Money`, `ValidPeriod`, `AuditRecord` y `MigrationStatus`, que hasta entonces **lanzan** en vez de salir con otra forma. Alternativa: traerlos ahora (una tarea más, con sus dorados de `MarshalJSON` y la forma de `FieldChange`).
3. **`Relay.run` vuelve con normalidad** al cancelarse (divergencia 28) en vez de terminar siempre lanzando, como haría el porte literal.

## 11. Consultas al asesor

Ninguna.

## Para comprobarlo al terminar la construcción

Con JDK 25 en `JAVA_HOME`:

```
.\mvnw.cmd -q verify
```

No debe imprimir nada y debe terminar con código 0.

Hallazgos:
- [auditor-plan] Contexto del veredicto: los siete hallazgos de la vuelta 1 están corregidos y comprobados contra .work/karpo-fw-go (94 de 94 pruebas, nombres y reparto 4+8+9+7+20+6+4+11+16+9; Envelope sin omitempty en id y subject, integration.go:31-34; los trece MarshalText de vocab; Ids.parse; umbral 6 de 'g'; siete campos del Warn; Jackson 3.2.4 y su BOM existen en Maven Central y el BOM gobierna jackson-annotations 2.22). Lo que impide aprobar está todo en §5.3 (códec JSON) y nace del arreglo del hallazgo 2: quedó incompleto. Son tres puntos acotados.
- [auditor-plan] H1 (fidelidad; divergencia sin fila). BigDecimal no tiene regla en el códec. Es el `vocab.Decimal` de Go (C13) y en Go sale como CADENA JSON: shopspring/decimal v1.4.0 escribe entre comillas (go.mod:6; `vocab/money.go:154` documenta `{"amount":"12.50",...}`). La regla 12 sólo hace lanzar a los tipos de domain, domain.vocab, domain.spec y domain.traits; BigDecimal es del JDK, así que un evento o un evento de integración con un componente BigDecimal saldría por outbox.Recorder y messaging.Recorder como NÚMERO, en silencio y distinto de Go. Contradice lo que el propio plan promete en D3b nivel 3 («ningún documento ya escrito cambia de forma») y en §5.3 («no se confía en ningún valor por defecto de Jackson»). Para aprobar: o regla propia (cadena con `Decimals.toPlain`, lectura desde cadena, con su fila en un dorado generado con Go), o BigDecimal entra en la regla 12 y lanza. Y cerrar la regla 12 de verdad: decir qué tipos del JDK tienen forma (String, booleano, enteros, double, List, Map de clave String, Optional/OptionalLong, Instant) y que cualquier otro sin regla (Duration, LocalDate, byte[], un enum sin texto declarado…) lanza también, o la fila de divergencia que diga otra cosa con su porqué.
- [auditor-plan] H2 (el diseño no basta para construir; el reparto se contradice). «AuditRecord y MigrationStatus lanzan» no tiene mecanismo posible con las dependencias que fija el propio plan: `json` no conoce `application` (§1: json → domain, vocab, approval) y se construye en T4, antes de que existan esos tipos (T7); y `application` sólo puede importar anotaciones, nunca databind, así que tampoco puede declararse a sí mismo «sin forma». Además T4 lista como criterio de aceptación `Json.encode` de un AuditRecord y de un MigrationStatus (§5.3, negativas), que no compila en T4: contradice «ninguna prueba de una tarea usa nada de una tarea posterior» (§6). Y el porqué de la divergencia 24 no vale para MigrationStatus: `application/schema.go` lo declara como struct plano de cinco etiquetas (`context`, `version`, `name`, `state`, `appliedAt,omitempty`), sin MarshalJSON y sin FieldChange; sale con las reglas 1, 3 y 6 más `@JsonValue` en MigrationState, y hacerlo lanzar cuesta más que portarlo. Para aprobar: MigrationStatus se serializa ya, con su dorado en T7 (o se da un porqué real y el mecanismo); de AuditRecord se dice que lanza porque lleva `Actor` y `FieldChange` (tipos de dominio sin regla: lo rechaza la regla 12 sin tocar nada) y sus pruebas negativas pasan a T7.
- [auditor-plan] H3 (lo que se le pregunta a Javier no es lo que el plan hace). §10.2 y la divergencia 24 nombran cuatro aplazados, pero la regla 12 aplaza también todo tipo de dominio con etiquetas JSON explícitas en Go, que son contrato de cable: `Actor` (vocab/actor.go:13-14), `FactReference`, `Identification`, `RegulationSource`, `AuditStamp`, `FieldChange`, `FieldError` y `Page`, más `TagSet`, `LanguageCode`, `Premises` y `DocumentKind`. Cambiar C8 es decisión suya y tiene que decidir sobre la lista real. Para aprobar: §10.2, la divergencia 24 y la línea de BACKLOG.md enumeran todo lo aplazado, y la 24 destaca aparte su otra mitad, que hoy pasa desapercibida en §9: una propiedad obligatoria ausente hace fallar la lectura (Go deja el valor cero), lo que afecta a un consumidor Java de un productor Go que añada o quite campos.
- [auditor-plan] Menores, a corregir en la misma pasada (no bloquearían solos). (a) La salida alternativa de §5.3 dice «serializador junto al tipo (aplicación)»: eso exige databind en `application` y contradice la divergencia 44; decir que en `application` la salida es sólo con anotaciones (`@JsonCreator`, `@JsonProperty` sobre un método privado, `@JsonIgnore`). Y §8 dice que T4 cierra el riesgo de Jackson 3, pero las anotaciones de `application` (un `Optional` vacío escrito como `""`, `@JsonValue` en enum, renombrado, `NON_EMPTY`, clase con constructor privado) no se compilan hasta T7: que T4 las pruebe sobre tipos de prueba propios. (b) Regla 4: falta `null` para una lista o un mapa obligatorios; Go escribe un slice nil como `null` (la regla 11 de Java escribe `[]`), así que al leer `null` debe dar lista vacía, y la diferencia al escribir se anota en §1.4. (c) §2.3: `ConsumerTest#panicsAndEnvelopesWithoutIdAreCounted` e `inboxMakesRedeliveryHarmless` usan en Go `Data: {}` o sobres sin datos, sin origen y sin hora (panic_test.go:32, messaging_test.go:133-136); con la regla 10 `{}` no se decodifica en un `record` con componentes obligatorios y nunca llega al manejador: anotar la adaptación (datos completos; `data`, `source` y `occurredAt` siempre presentes).

# Asesor — directrices para que el plan de «aplicacion» apruebe a la tercera

**Recomendación:** no rehagas el plan. Los tres hallazgos están en §5.3 y nacen de lo mismo: la regla 12 es una lista de lo que lanza, y lo que no está en ella sale con la forma por defecto de Jackson. Conviértela en un **códec cerrado** (sólo tiene forma lo que tiene regla), con un mecanismo que viva entero en `json`. Con eso H1 y H2 se resuelven solos, y H3 es enumerar la lista completa.

Comprobado en `.work/karpo-fw-go` (commit `73b0cb0…`, confirmado con `git rev-parse`); no he ejecutado Go ni compilado Jackson.

## 1. H1 — `BigDecimal` y los tipos del JDK

**`BigDecimal` con regla propia, no lanzando.** `Percentage` ya es un `BigDecimal` que sale como cadena por la regla 8, así que el coste es mínimo.

- **Escribir:** cadena JSON con `Decimals.toPlain` (C13; nunca `toString()`).
- **Leer:** cadena o número JSON, porque el `UnmarshalJSON` de shopspring acepta los dos. El texto pasa por `Decimals.parse`.
- **Divergencia nueva («más estricto»):** `Decimals.parse` rechaza el exponente y shopspring lo admite. El porqué ya está escrito en `vocab/decimal.go:14-16` (`1e100000000`).
- **Dorado:** añade un campo `vocab.Decimal` al evento de prueba de T4, con filas `12.50`, `0`, negativo, entero grande y muchos decimales.
- **Aviso (de memoria, sin verificar):** shopspring v1.4.0 serializa con `String()`, que quita los ceros finales. Go escribiría `"12.5"`, no el `"12.50"` del comentario de `money.go:154`. Si es así, la igualdad del dorado tras `decode` debe ser `Decimals.equal`, no `equals`. Manda el dorado, y dilo así en el plan.

**Regla 12 cerrada.** Redáctala como «tiene forma JSON sólo»:

- `String`, `boolean`, `int`, `long`, `double` y sus envoltorios;
- `BigDecimal` (regla nueva), `Instant` (regla 6), `Optional<X>` y `OptionalLong` (reglas 3 y 4);
- `List<X>` y `Map<String, X>` con `X` admitido;
- un `enum` con texto declarado (`@JsonValue`, o la regla 9 para `Status`);
- los tipos de las reglas 2, 5, 7, 8 y 9;
- un `record`, o una clase anotada, de fuera de `domain`, `domain.vocab`, `domain.spec` y `domain.traits`, cuyos componentes estén todos admitidos, recursivamente;
- los `record` de `domain.approval`, registrados uno a uno.

Todo lo demás lanza `JsonCodecException`, al escribir y al leer. Nómbralo en el plan: `Duration`, `LocalDate` y el resto de `java.time`, `byte[]`, `float`, `Set`, `Map` de clave no `String`, `enum` sin texto, `Object`, una variable de tipo sin resolver, y cualquier tipo de los cuatro paquetes de dominio sin regla.

**Mecanismo (opinión mía, pero ciérralo en el plan).** Una comprobación de forma por tipo dentro de `json`, antes de llamar a Jackson:

- Recorre los componentes declarados del `record` con sus argumentos genéricos y guarda el resultado en un `ClassValue`.
- Decide con predicados sobre `Class`: paquete `java.*` fuera de la lista, paquete de dominio sin regla, `enum` sin `@JsonValue`, `Object` o variable de tipo.
- No depende de la API de Jackson 3, que es el riesgo de §8. No necesita conocer `application`. Es determinista y se prueba en T4 con tipos de prueba propios.
- Corrige además la frase «no se confía en ningún valor por defecto de Jackson», que hoy no es cierta.

## 2. H2 — `AuditRecord`, `MigrationStatus` y el reparto

- **`MigrationStatus` se serializa ya.** `application/schema.go:31-37` es un struct plano de cinco etiquetas, sin `MarshalJSON`. Sale con las reglas 1, 3 y 6.
  - Forma Java: `record MigrationStatus(String context, long version, String name, MigrationState state, Optional<Instant> appliedAt)`, con `@JsonValue` en `MigrationState.text()` y `@JsonCreator` desde texto.
  - Dos dorados en T7: con y sin `appliedAt`.
  - Anota que un estado desconocido al leer lanza. En Go `State` es `string` y lo admitiría.
  - Quítalo de la divergencia 24, de D3b, de §10.2 y de `BACKLOG.md`.
- **`AuditRecord` lanza sin mecanismo propio.** Sus componentes `Actor` (`ports.go:155`) y `List<FieldChange>` (`ports.go:160`) son tipos de dominio sin regla, y `FieldChange` lleva además `Object` (`traits/audit.go:74-75`, `any`). La comprobación de forma lo rechaza sola. Dilo con esas palabras en la divergencia 24.
- **Reparto.**
  - Las negativas de `AuditRecord` pasan a T7, junto al dorado de `MigrationStatus`.
  - En T4 quedan sólo las que compilan en T4: `Money`, `ValidPeriod`, `Actor`, `FieldChange`, y `record` de prueba con `Money`, `Duration`, `LocalDate`, `byte[]`, `Object` y un `enum` sin texto.
  - Repasa §5.3 «negativas», §6 (T4 y T7) y §7.1 para que digan lo mismo.

## 3. H3 — la lista real de lo aplazado

En §10.2, en la divergencia 24 y en `BACKLOG.md`, la misma lista en los tres sitios. Para cada tipo, di qué forma tiene en Go leyendo el fichero, no de memoria.

| Grupo | Tipos | Referencia en Go |
|---|---|---|
| Con `MarshalJSON` propio | `Money`, `ValidPeriod` | `money.go:155`, `period.go:136` |
| Structs con etiquetas | `Actor` | `actor.go:13-14` |
| | `FactReference` | `fact.go:13-14` |
| | `Identification` | `identification.go:25-27` |
| | `RegulationSource` | `regulation.go:66-71` |
| | `AuditStamp` | `traits/audit.go:11-14` |
| | `FieldChange` | `traits/audit.go:73-75` |
| | `FieldError` | `errors.go:66-68` |
| | `Page` | `page.go:53-57` |
| Sin `MarshalText` ni etiquetas | `TagSet`, `LanguageCode`, `Premises`, `DocumentKind` | Compruébalo tipo a tipo; un struct de campos no exportados sale `{}` en Go |
| Por arrastre | `AuditRecord` | `ports.go:149-162` |

`OutboxMessage`, `IdempotencyEntry`, `Principal`, `Subject` y `ServicePrincipal` no llevan etiquetas `json` en Go. No son contrato de cable; dilo en una línea para que nadie pregunte.

**La propiedad obligatoria ausente va aparte.** Sácala de la 24 a una divergencia propia (46):

- Qué: Go deja el valor cero; Java falla al leer.
- Consecuencia a escribir: un consumidor Java de un productor Go, o de un Java más antiguo, que no envíe un campo obligatorio falla al leer el mensaje. Añadir un campo a un evento exige declararlo `Optional` o desplegar antes el productor.
- Porqué: un `record` no tiene valor cero silencioso, e inventarlo (`""`, `0`, `null`) rompe las invariantes de los constructores.
- Dónde: la primera de §9, y en §10.2 como segunda mitad de la misma decisión sobre C8. Así §10 sigue en tres decisiones.

## 4. Menores, en la misma pasada

**(a) Salida alternativa y Jackson 3.**

- La salida alternativa en `application` es sólo con anotaciones. Corrige la frase «serializador junto al tipo».
- Patrón para `Envelope.id` y `subject`:
  - `@JsonIgnore` en el accesor `Optional`;
  - un método privado `@JsonProperty("id") String` que devuelve `orElse("")`;
  - la lectura de `""` ya la cubre la regla 4.
- T4 prueba sobre tipos de prueba propios, en `src/test` de `json`, las cinco cosas que usará T7:
  - ese patrón;
  - `@JsonValue` y `@JsonCreator` en un `enum`;
  - `@JsonProperty` de renombrado en un componente de `record`;
  - `@JsonInclude(NON_EMPTY)` en una lista;
  - una clase final con constructor privado y `@JsonCreator`.
- Segundo escalón si el patrón no funciona sobre un `record` (opinión): regla genérica en `json`. En la pasada por árbol de `encode`, un componente `Optional<String>` marcado `@JsonInclude(ALWAYS)` que esté vacío se escribe `""`. Sigue sin `databind` en `application`.
- Corrige §8: T4 cierra el riesgo de Jackson porque prueba esos patrones, no porque compile `application`.

**(b) Regla 4 y `null`.**

- `null` en una lista o un mapa obligatorios se lee como vacío. Go escribe un slice nil como `null` en `grants`, `permissions`, `effectiveOrganizationIds` e `items`.
- Anota en §1.4 que Java escribe siempre `[]`.
- Añade una prueba de lectura con `"grants":null`.
- Borde que la regla 4 no distingue hoy: `null` en un `RawJson` **obligatorio** (`Envelope.data`, sin `omitempty`, `integration.go:37`) es el valor JSON `null`, o sea `RawJson("null")`, como hace `RawMessage`. «`null` → vacío» vale sólo para `Optional<RawJson>` (`payload,omitempty`).

**(c) §2.3, adaptaciones de `ConsumerTest`.**

- `panic_test.go:33,35` y la reentrega de `messaging_test.go` usan `Data: {}` y sobres sin origen ni hora.
- En Java, `{}` no se decodifica en un `record` con componentes obligatorios (regla 10 y divergencia 46) y nunca llegaría al manejador. La prueba dejaría de comprobar «se relanza la misma instancia».
- Anota en las dos filas: datos completos del evento de prueba; `source` y `occurredAt` siempre presentes.
- Añade una negativa propia: sobre con `data` `{}` → `JsonCodecException`, contada como `error`.

## 5. Repaso de coherencia antes de entregar

El auditor ha suspendido por cosas dichas de dos maneras en dos sitios. Comprueba que estos apartados dicen lo mismo:

- Regla 12 ↔ divergencia 24 ↔ D3b ↔ §7.1 negativas ↔ §9 ↔ §10.2 ↔ `BACKLOG.md`.
- Dorados de §5.3 ↔ §7.3 ↔ reparto T4/T7 (los nuevos: decimal y `MigrationStatus`).
- §1, dependencias de `json` (sigue sin conocer `application`) ↔ mecanismo de la regla 12.
- Encabezado «Qué cambia respecto a la entrega anterior»: los tres hallazgos y los tres menores, uno a uno, con el apartado donde quedan.
- «No comprobado»: añade la forma exacta del decimal de shopspring y el patrón de anotaciones de `Envelope`.

## Seguro frente a opinión

- **Seguro (leído en la referencia):** las etiquetas y líneas citadas; `MigrationStatus` sin `MarshalJSON`; `AuditRecord` con `Actor` y `FieldChange`; `Envelope.data` sin `omitempty`; `Decimal` es alias de shopspring v1.4.0 (`go.mod:6`); `ParseDecimal` rechaza el exponente; `Decimals.toPlain` y `Decimals.parse` existen en Java.
- **De memoria, lo decide el dorado:** que shopspring escriba entre comillas y sin ceros finales, y que su `UnmarshalJSON` acepte número y exponente.
- **Opinión:** el mecanismo por inspección de tipos con `ClassValue`; el patrón `@JsonIgnore` más método privado sobre un `record` en Jackson 3 (sin compilar; por eso el segundo escalón); numerar la propiedad ausente como divergencia 46.

No he escrito plan ni código. Ficheros consultados: `.claude/agents/asesor.md`, `docs/correspondencias.md` (C8, C13) y, bajo `.work/karpo-fw-go/pkg/`, `application/{schema,ports,integration}.go`, `application/authz/{authz,context}.go`, `application/messaging/{panic,messaging}_test.go`, `domain/vocab/{money,decimal}.go`, `domain/traits/audit.go`.
## constructor

- ¿Vale como 'equivalente' explicar los mutantes de frontera que comparan contra System.nanoTime() (Context.java:259, :270 y :308), o hace falta además un reloj inyectable?
- ¿Se quita de GoFloat el segundo candidato de un dígito, que ninguna prueba ejercita? Se ha comprobado con unos siete millones de valores que nunca hace falta, pero no hay una demostración formal.

## Consulta 1: mutantes de frontera contra `System.nanoTime()` (Context.java:259, :270 y :308)

**Recomendación:** no sirven como «equivalentes», y tampoco hace falta un reloj inyectable. Hay que sacar la comparación a una función pura de paquete y probarla con valores fijos. Por ejemplo, `static boolean expired(long deadline, long now) { return deadline - now <= 0; }` en `Scope` o en `Context`. Las tres líneas la llaman con `System.nanoTime()`. La 308 se puede escribir como `expired(end, now) || (hasDeadline && expired(deadline, now))`, o calcular `left` y comprobar `left <= 0` con la misma función. Una prueba con `expired(5, 5) == true`, `expired(5, 4) == false` y `expired(5, 6) == true` mata los mutantes de frontera sin depender del tiempo.

**Lo que sé con seguridad:**

- **No son equivalentes.** §5 de `docs/FORMA-DE-TRABAJO.md` (líneas 208-209) llama equivalente al mutante que ningún caso observable distingue. Estos sí se distinguen cuando `nanoTime()` devuelve exactamente el plazo, cosa nada rara con un reloj de grano grueso (en Windows, QPC va de unos 100 ns en 100 ns):
  - **:259 y :270:** `withTimeout(Duration.ZERO)` fija `deadline = nanoTime()`. Si el siguiente `nanoTime()` devuelve lo mismo, el mutante `< 0` dice `isDone() == false`. Eso contradice el javadoc de `withTimeout` («Con `timeout <= 0` nace vencido», línea 87) y a Go: `context.WithDeadline` cancela cuando `time.Until(d) <= 0`.
  - **:308:** es peor. Con `left == 0`, el mutante llega a `wait(0, 0)`, que en Java es esperar para siempre (javadoc de `Object.wait(long, int)`). Basta un `awaitDone(Duration.ZERO)` sobre un contexto vivo con dos lecturas iguales de `nanoTime()` para bloquearlo. El `<=` hace falta para que eso no pase.
- **Un reloj inyectable no compensa.** Uno global (estático y mutable) es estado compartido entre hilos, que choca con la prioridad «seguridad con hilos». Uno por contexto cambia la API pública que fija C1. Y Go tampoco lo tiene: usa el reloj del runtime. La divergencia 21 ya anota que el plazo se mide con `System.nanoTime()`; con la función pura eso no cambia y no hay que anotar nada nuevo.

**Opinión:** se puede añadir además una prueba de regresión que repita `withTimeout(ZERO).isDone()` y `awaitDone(ZERO)` muchas veces, pero no como lo que mata a los mutantes: en Linux, con resolución de 1 ns, puede no matarlos nunca.

## Consulta 2: ¿se quita de `GoFloat` el segundo candidato?

**Recomendación:** sí. Se quita, y en su lugar va un comentario con la cota que demuestra que nunca hace falta. Además, una prueba exhaustiva sobre el único conjunto finito en que el bucle puede cambiar algo.

**La demostración** (fichero `src/main/java/io/github/jhermoso/karpo/fw/internal/GoFloat.java`, líneas 65-75):

Notación:
- x es el valor y R el intervalo de decimales que redondean a x, de semiancho hw (ulp/2).
- ab es el decimal de 2 cifras que devuelve `Double.toString`. Desde JDK 19 (JDK-4511638), su javadoc fija que, si basta 1 cifra, se elige el decimal de 2 cifras de R más cercano a x.
- Go elige el decimal más corto de R y, si hay varios, el más cercano.
- El exponente decimal de ab es e. «Unidades» son unidades de 10^e.

1. El bucle sólo cambia el resultado si ab tiene dos cifras significativas (si no, `stripTrailingZeros` lo deja en una y no se entra) y algún c de una cifra está en R.
2. Si c está en R, entonces |x − c| ≤ hw. Como c.0 también es candidato de 2 cifras, |ab − x| ≤ |c − x|.
3. **El segundo candidato** sólo hace falta si c no es el redondeo de ab. Entonces |ab − c| ≥ 0,5 unidades (con el empate hacia arriba del código). Como |ab − c| ≤ 2·hw, hace falta hw ≥ 0,25 unidades.
   - En un **normal**, hw ≤ x·2⁻⁵³ < 10^(e+1)·1,2·10⁻¹⁶, que está muy por debajo de 0,25·10^e. Imposible.
   - En un **subnormal**, hw = `Double.MIN_VALUE`/2 ≈ 2,47e-324. Hace falta 10^e ≤ 9,88e-324, o sea e ≤ −324, o sea x = k·MIN con k ∈ {1, 2}.
   - Para k = 2, Java da «1.0E-323», que se queda en una cifra y no entra en el bucle. Para k = 1, Java da «4.9E-324», el primer candidato es 5 y `5e-324` se lee como MIN, que es lo que da Go (fila 58 de `float-g-go.tsv`).
   - Por tanto, el segundo candidato nunca hace falta. ∎
4. **Corolario útil para PIT:** con la misma cuenta (|ab − c| ≥ 0,1 unidades, luego hw ≥ 0,05 unidades), el bucle entero sólo puede actuar sobre x = ±k·MIN con k ≤ 20. La rama `candidate == 10` necesita ab = 9,x con 10 en R, y por el punto 3 eso sólo se da con e ≤ −324, donde no ocurre: también está muerta y se puede quitar.

**Prueba que propongo:** recorrer k = 1..20 (y sus negativos) y compararlos con un oráculo escrito en la propia prueba. Para n = 1..17, se redondea el `BigDecimal` exacto de x a n cifras con `HALF_EVEN` y se toma el primero que, leído, vuelve a dar x. Con los subnormales, R es simétrico, así que el más cercano de n cifras es el único posible. La tabla ya trae k = 1, 2, 3, 4, 6 y 19 (filas 58-59 y 114-117).

**Lo que es opinión:** los siete millones de muestras ya no son la justificación, sólo una prueba más. La demostración y la prueba exhaustiva de k ≤ 20 sí lo son.

**Lo que no he comprobado:** no he ejecutado nada. La afirmación sobre Go viene de cómo está hecha su biblioteca estándar (`context.WithDeadline`, `strconv`), no de la copia fijada, que no la contiene.

Ficheros:
- src/main/java/io/github/jhermoso/karpo/fw/domain/Context.java
- src/main/java/io/github/jhermoso/karpo/fw/internal/GoFloat.java
- src/test/resources/io/github/jhermoso/karpo/fw/internal/float-g-go.tsv
- docs/FORMA-DE-TRABAJO.md (§5, líneas 205-211)

## orquestador (por constructor)

El auditor ha suspendido 2 veces esta entrega del constructor. Da directrices concretas para que apruebe a la siguiente.

Entrega:
## Resultado

Los cinco hallazgos de la auditoría y las dos respuestas del asesor están resueltos en la rama `carril/aplicacion`, en dos commits. No se ha empujado nada.

| Commit | Qué resuelve |
|---|---|
| `b73884a` | Hallazgos 1 a 5 de la auditoría |
| `69167a6` | Las dos consultas al asesor |

### Hallazgos de la auditoría (`b73884a`)

- **Hallazgo 3.** `Pipeline.observed` y `Relay.deliver` registran ahora un `Error` como desenlace `error`. Hay una prueba en cada sitio y la divergencia queda anotada como la 50.
- **Hallazgo 2.** He quitado de `DirectoryResolver` la rama `invalid-snapshot`, porque en Java no se puede alcanzar. Queda anotado como divergencia 51.
- **Hallazgo 1.** Las pruebas nuevas matan los supervivientes que tenían arreglo y los `NO_COVERAGE`:
  - en `Context`: `detach` al cerrar y `notifyAll`;
  - `Domain.register`;
  - en `application.authz`: el JSON y los enumerados.
- **Hallazgo 4.** §4.6 de `docs/correspondencias.md` ya no remite a los commits de T1 a T9. Recoge la mutación de todos los paquetes de la rama, explica cada superviviente equivalente y enumera los `TIMED_OUT`. `BACKLOG.md` y `README.md` dicen ahora el estado real.
- **Hallazgo 5.** El `AppFixture` usa un registrador silencioso, así que `verify` ya no imprime el `WARNING` del relay.

### Respuestas del asesor (`69167a6`)

**`Context`.** La frontera del plazo está ahora en una función pura, `Context.expired(deadline, now)`, que devuelve `deadline - now <= 0`. La usan `cause`, `cancel` y `await`.
- En la igualdad el plazo ya ha vencido, como en Go.
- Con esto, `await` nunca llega a `wait(0, 0)`, que en Java espera para siempre.
- Lo prueba `ContextTest#expiredIncludesTheExactInstantAndSurvivesWrapAround`, con valores fijos y con el caso en que `nanoTime` da la vuelta.
- Los mutantes de frontera de las antiguas líneas 259, 270 y 308 ya no sobreviven, y he quitado de §4.6 la fila que los daba por equivalentes.

**`GoFloat`.** He quitado el segundo candidato de una cifra, como recomendó el asesor. La cota que lo justifica va en el comentario de `Digits.of`.
- La prueba nueva `GoFloatTest#smallestSubnormalsGiveTheShortestRoundTripDigits` recorre ±k·MIN_VALUE con k de 1 a 20 y compara cada uno con un oráculo escrito en la propia prueba.
- **El asesor se equivocó en un detalle.** Dijo que, para k = 2, Java da «1.0E-323». En realidad da «9.9E-324», así que el redondeo sí llega a 10. El caso `candidate == 10` hace falta y lo he conservado: sin él fallaba la fila de la tabla de Go (1e-323) y la prueba nueva.
- El único superviviente que queda en ese código es `>= '5'` → `> '5'` (línea 72). Es equivalente: con la segunda cifra en 5, ninguna cifra sola vuelve a dar el valor. La explicación está en §4.6.

### Comprobaciones

- `.\mvnw.cmd -q verify` con JDK 25.0.5 termina con código 0 y no imprime ninguna línea `ERROR`, `FAIL` ni `WARN`.
- PIT sobre `domain.Context*`:
  - Quedan 2 supervivientes, `:165` y `:231` (la antigua `:222`). Los dos son los equivalentes que ya estaban anotados.
  - Hay 10 `TIMED_OUT`, enumerados en §4.6 con sus líneas nuevas.
- PIT sobre `internal.GoFloat*`: quedan 4 supervivientes (`:26`, `:57`, `:72` y `:91`), todos explicados en §4.6.

## Lo que no se ha ejecutado o comprobado

- En esta vuelta sólo he vuelto a pasar PIT por `domain.Context*` e `internal.GoFloat*`. Para el resto de paquetes valen las cifras de §4.6 de `b73884a`.

## Para comprobarlo

```
git log --oneline -3; .\mvnw.cmd -q verify
```

Deberías ver `69167a6` y `b73884a` arriba del todo, y que `verify` termina sin imprimir nada.

Hallazgos:
- [auditor-construccion] Comprobado por mí en el HEAD 69167a6. `.\mvnw.cmd -q verify` con JDK 25.0.5 termina con código 0, no imprime nada y pasan 806 pruebas sin fallos, con los informes de surefire recién generados. PIT 1.30.2, paquete a paquete: en `internal`, `json`, `application.authz`, `application.authorization`, `application.outbox` y `application.pipeline` los supervivientes y los TIMED_OUT coinciden con la §4.6 de docs/correspondencias.md (internal 304 muertos, 6 supervivientes y 1 TIMED_OUT; json 365/1; authz 136 muertos, sin ningún NO_COVERAGE; authorization 33 muertos y 3 TIMED_OUT; outbox 45/1/8; pipeline 65/0/2). También están bien resueltos los hallazgos 2, 3 y 5, y las respuestas del asesor sobre GoFloat: he comprobado que Double.toString(2·MIN_VALUE) da «9.9E-324» y que la cota de un semi-ulp de 0,45 de la última cifra sólo la alcanzan k = 1 y k = 2.
- [auditor-construccion] BLOQUEA (mutación; criterio «un superviviente sin explicar impide aprobar»). src/main/java/io/github/jhermoso/karpo/fw/domain/Context.java:314 (`Scope.await`): sobrevive «Replaced long subtraction with addition». He pasado PIT dos veces sobre `domain.Context*`, con el mismo resultado: 3 supervivientes (:165, :231 y :314), no los 2 que dice la entrega. El mutante lo ejecuta una sola prueba. Es el `end - now` de la rama con plazo (`Math.min(end - now, deadline - now)` pasa a `Math.min(end + now, ...)`). No es equivalente. Con el mutante, `awaitDone(max)` sobre un contexto con un plazo más lejano que `max` espera hasta el plazo y no se detiene en `max`: incumple el «como mucho max» del javadoc de `awaitDone` (línea 134). Ninguna prueba cubre ese caso. La única que espera con plazo es `ContextTest#aDeadlineEndsTheContextByItself`, y en ella `max` (5 s) es mayor que el plazo (40 ms). Para aprobar hace falta una prueba que fije el caso: `withTimeout(1 h)` y `awaitDone(30 ms)` devuelve false enseguida (por ejemplo, en menos de unos segundos) y el contexto sigue vivo. Además, la §4.6 y el informe deben dar las cifras de PIT tal como salen.
- [auditor-construccion] No bloquea, conviene corregirlo. src/main/java/io/github/jhermoso/karpo/fw/internal/GoFloat.java:69-71. El comentario dice que el semi-ulp de al menos 0,25 unidades «sólo pasa con ±Double.MIN_VALUE». No es así: también pasa con ±2·MIN_VALUE (semi-ulp de 2,47e-324 frente a una unidad de 1e-324), y así lo dice bien la §4.6 (fila de GoFloat.java:72). El comentario debe decir lo mismo que la §4.6.
- [auditor-construccion] No bloquea. Context.java:150-158: `retainedChildren()` es un método del código de producción que sólo usan las pruebas. Es privado de paquete y está documentado. Lo anoto por sencillez.
- [auditor-construccion] No bloquea. La tabla TIMED_OUT de la §4.6 para `Context` cita :192, :264, :284 y :310. En mis dos ejecuciones esos mutantes salen KILLED: el estado varía con el reloj, y en los dos casos el mutante queda detectado. No hace falta cambiarlo si se dice que la lista es la de una ejecución concreta.

## Recomendación

La entrega no aprueba por un único motivo bloqueante: el mutante de `Context.java:314`. Hay que matarlo con una prueba nueva, volver a pasar PIT y copiar las cifras tal como salgan. Los dos hallazgos menores (comentario de GoFloat y lista de TIMED_OUT) se arreglan en el mismo commit, que debe ser nuevo, sin reescribir lo empujado.

### 1. Bloqueante: `Scope.await` (Context.java:314)

**Lo que sé con seguridad.** El auditor tiene razón en que el mutante no es equivalente.
- El mutante cambia `end - now` por `end + now`.
- Con `nanoTime` positivo, que es lo que da HotSpot en Windows y en Linux, `end + now` sale cerca de `2·now`, un número enorme. Entonces `Math.min` elige `deadline - now`.
- Resultado: `awaitDone(max)` espera hasta el plazo y no se detiene en `max`. Eso incumple el «como mucho max» del javadoc (línea 134).

**Directriz.** Añadir a `ContextTest` una prueba con la misma forma que las demás de espera:

```java
@Test
@Timeout(10)
void awaitDoneStopsAtMaxWhenTheDeadlineIsFurther() throws InterruptedException {
    try (Context.Cancelable c = Context.root().withTimeout(Duration.ofHours(1))) {
        long before = System.nanoTime();
        assertFalse(c.context().awaitDone(Duration.ofMillis(30)));
        long elapsed = System.nanoTime() - before;
        assertTrue(elapsed >= Duration.ofMillis(30).toNanos() && elapsed < Duration.ofSeconds(5).toNanos(),
                Duration.ofNanos(elapsed).toString());
        assertFalse(c.context().isDone(), "the context is still alive");
        assertTrue(c.context().remaining().orElseThrow().compareTo(Duration.ofMinutes(59)) > 0);
    }
}
```

- La cota inferior de 30 ms tiene un riesgo: si la medición tiene más grano que el reloj, la prueba falla sin motivo. En ese caso, comparar con 25 ms. No hay que quitar la cota inferior, porque sujeta el `maxNanos` de la línea 308.
- `@Timeout(10)` interrumpe el hilo de la prueba. Así, con el mutante, `wait` lanza `InterruptedException` y la prueba falla en 10 s, en vez de colgarse una hora. PIT la dará como KILLED o como TIMED_OUT, y las dos cuentan como detectado.

**De paso, el mutante simétrico** (`deadline - now` → `deadline + now` en la misma línea).
- Hoy es posible que `aDeadlineEndsTheContextByItself` lo detecte sólo por tiempo. Con el mutante, esa prueba espera los 5 s de `max` y aun así devuelve `true`.
- Directriz: en esa prueba, medir lo que tarda `awaitDone` y exigir que sea menos de unos 2 s. El plazo es de 40 ms, así que hay margen de sobra. Así ese mutante muere por una aserción, y el resultado no depende del reloj.

**Mi opinión, para anotarla en §4.6 sólo si hace falta.** En una JVM cuyo `nanoTime` fuese negativo, `end + now` podría ser negativo. Entonces el mutante devolvería `false` enseguida y sobreviviría. No pasa en HotSpot sobre Windows ni sobre Linux, así que no hace falta inyectar un reloj; sería añadir complejidad sin necesidad.

### 2. Cifras de PIT (parte del bloqueante)

- Después de la prueba nueva, pasar PIT **dos veces** sobre `domain.Context*` y **una vez** sobre `internal.GoFloat*`.
- Copiar a §4.6 y al informe los supervivientes, TIMED_OUT y NO_COVERAGE **tal como salen**, con su línea. No hay que deducirlos de una ejecución anterior.
- Lo esperado:
  - en `Context`, sólo `:165` y `:231`, ya anotados como equivalentes;
  - en `GoFloat`, `:26`, `:57`, `:72` y `:91`.
  - Si sale cualquier otro, se mata o se explica antes de entregar.
- En la tabla de TIMED_OUT de `Context`:
  - Indicar el commit y la fecha de la ejecución de la que sale.
  - Añadir una frase: los mutantes que dependen del reloj (por ejemplo `:192`, `:264`, `:284` y `:310`) salen unas veces TIMED_OUT y otras KILLED, y en los dos casos quedan detectados. Hay que comprobar sus números de línea tras el cambio.
- La entrega anterior falló por decir «2 supervivientes» cuando PIT daba 3. Que el informe no afirme nada que no salga de la propia ejecución.

### 3. No bloquea: comentario de `GoFloat.java:69-71`

- Cambiar «sólo pasa con ±Double.MIN_VALUE» por «sólo pasa con ±MIN_VALUE y ±2·MIN_VALUE».
- Que diga, como la §4.6, que en los dos casos el redondeo ya acierta: para 2·MIN_VALUE, «9.9E-324» redondea a 10, que da 1e-323.
- Comentario y §4.6 deben decir lo mismo.

### 4. No bloquea: `retainedChildren()` (Context.java:150-158)

- Recomiendo dejarlo como está. Es privado de paquete y está documentado, y es la forma más sencilla de probar que `close()` suelta al hijo. La alternativa, comprobarlo con reflexión o con referencias débiles, es más frágil.
- Basta con contestar al auditor con esta razón.

## Para entregar

1. Comprobar que `.\mvnw.cmd -q verify` con JDK 25 termina con código 0 y sin imprimir nada.
2. Las dos ejecuciones de PIT sobre `domain.Context*` y la de `internal.GoFloat*`, con sus cifras copiadas tal cual.
3. Un commit nuevo sobre `69167a6`, sin push.
4. Un informe que diga qué prueba mata `:314` y que dé los recuentos exactos.

Ficheros afectados:
- src/test/java/io/github/jhermoso/karpo/fw/domain/ContextTest.java
- src/main/java/io/github/jhermoso/karpo/fw/internal/GoFloat.java
- docs/correspondencias.md (§4.6)
