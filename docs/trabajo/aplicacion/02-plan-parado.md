3 vueltas sin aprobar

- [auditor-plan] BLOQUEA (único). §5.3 «Mecanismo de la regla 12» manda que `messaging.Recorder.on` llame a `Json.requireShape` al componer. La clase que recibe `on` es el evento de DOMINIO que se traduce, y ese registrador nunca lo serializa: en Go `messaging.On[E domain.Event]` sólo despacha por tipo (`application/messaging/messaging.go:74-87`) y lo único que pasa por `json.Marshal` es el evento de integración que devuelve el traductor (`messaging.go:121`). Con la comprobación, un evento de dominio con un tipo sin forma JSON (Money, Actor, Duration, Set...) que sólo se traduce a un evento de integración de tipos planos falla al arrancar en Java y funciona en Go; además es incoherente con `use(Translator)`, que no comprueba nada. Es una divergencia más estricta que no figura en la tabla 21-48 y no tiene el porqué admitido (quitarla es más sencillo, no más complejo). Como el constructor sólo recibe el plan y PIT obligará a fijar la comprobación con una prueba, quedaría cementada. Para aprobar: quitar `messaging.Recorder.on` de esa lista (quedan `events.Registry.register`, `Consumer.handle` y `Pipeline.idempotent`, que sí codifican o decodifican la clase que reciben); el evento de integración sin forma falla en `record`, dentro de la unidad de trabajo, como en Go. Si se quisiera conservar, haría falta su fila de divergencia con un porqué válido, que no veo.
  - [auditor-plan] Menor, en la misma corrección. La regla 12 da forma JSON a `approval.State` («registrados uno a uno»). En Go `State` no lleva etiquetas `json` (`domain/approval/approval.go:103-119`: saldría con claves `Company`, `Action`..., y los ceros escritos), nada lo serializa (`persistence/approvals` lo monta columna a columna) y el plan no le da dorado: es justo el «documento distinto del de Go, en silencio» que la divergencia 24 (ii) dice evitar, y el mismo caso que `Premises`, que sí se aplaza. Además el texto es ambiguo: `domain.approval` no está entre los cuatro paquetes cerrados, así que la regla genérica ya admite todos sus `record` (también `Action.Segments`) y el «uno a uno» no decide nada. Elegir una de las dos y escribirla: (a) `domain.approval` es cerrado y sólo tienen forma los cuatro eventos y `Target` (`State` y `Segments` lanzan), o (b) cae en la regla genérica y `State` se añade a la frase de §2.2 «no son contrato de cable» (con `OutboxMessage`, `IdempotencyEntry`, `Principal`, `Subject`, `ServicePrincipal`), frase que debe ir dentro de la divergencia 24.
  - [auditor-plan] Menor. `encoding/json` empareja las claves sin distinguir mayúsculas al leer; Jackson sí las distingue, y con la divergencia 46 una clave con otra caja pasa de «leída» a «propiedad obligatoria ausente». Una línea en §1.4 que lo anote como diferencia, o activar en el `JsonMapper` de `json` la lectura sin distinguir caja y decirlo.
  - [auditor-plan] Menor. El plan remite tres veces al «análisis §1.3» (§2.2, cabecera de §5 y §5.7) para el inventario de símbolos. El constructor recibe sólo el plan y `01-analisis.md` no se escribe hasta la fase «Memoria», después de construir. Sustituir la remisión por «los ficheros de Go del paquete de origen de la tabla de §1» (ya basta con eso) o decir que la sesión escribe antes el análisis en `docs/trabajo/aplicacion/`.
  - [auditor-plan] Comprobado y conforme, para que el arbitraje no lo reabra. H1: regla 13 y lista cerrada con mecanismo (`Shapes`, reflexión del JDK, `ClassValue`); leído `shopspring/decimal` v1.4.0 en la caché de módulos: `MarshalJSON` escribe `"` + `String()` + `"`, `String()` quita los ceros finales, `UnmarshalJSON` acepta cadena o número, admite exponente y deja el cero con `null`; coincide con la regla 13 y la divergencia 47, así que `decimal-go.json` saldrá `"12.5"`. H2: `MigrationStatus` es el struct plano de `schema.go:31-37` y se serializa con dos dorados en T7; `AuditRecord` cae por `Actor` y `FieldChange` sin que `json` lo nombre; T4 sólo usa tipos que existen en T4. H3: la tabla de aplazados coincide línea a línea con las etiquetas de Go (las 15 filas) y no falta ningún tipo con etiqueta `json` de `domain` ni de `application`; la divergencia 46 es propia y encabeza §9. Menores (a), (b) y (c): resueltos; `messaging_test.go:135,138` y `panic_test.go:33,35` dicen lo que el plan dice. `Percentage`: `MarshalText` escribe los puntos sin `%` y `Percentage.toString()` añade `%`; los otros doce `toString()` de Java devuelven el mismo texto que el `MarshalText` de Go (leídos los trece). Las 94 pruebas de Go (recuento por fichero y nombres) tienen su fila, y la suma por tarea da 94. Jackson 3.2.4 existe en Maven Central y la 3.3.0 es del 2026-11-24. Bus, broker, outbox, pipeline, idempotencia y consumidor, cotejados con el Go: fieles. No ejecutado por mí: Go (la guarda de memoria del equipo bloqueó `go run`) ni Maven; nada de Jackson 3 está compilado, como el propio plan reconoce en §8.

---

# Plan — tarea «aplicacion» (tercera entrega: códec JSON cerrado)

Rama `carril/aplicacion`. Referencia: `.work/karpo-fw-go` en `73b0cb00dc385b0d78bfd00878421dfe608c00c0` (confirmado con `git rev-parse`). Rutas de Go relativas a `.work/karpo-fw-go/pkg/`; paquetes Java relativos a `io.github.jhermoso.karpo.fw` (`src/main/java/io/github/jhermoso/karpo/fw/`).

**Resultado:** 27 paquetes Java nuevos y 2 modificados (`domain`, `internal`), una dependencia que ya estaba aprobada (Jackson), 14 tareas de construcción en serie, las 94 pruebas de Go con equivalente JUnit, y pruebas con hilos nuevas para bus, broker, caché, outbox e idempotencia. No hay consultas al asesor.

**Qué cambia respecto a la entrega anterior.** Todo está en el códec JSON; el resto del plan no se ha tocado.

| Hallazgo | Qué se ha hecho | Dónde |
|---|---|---|
| **H1** `BigDecimal` sin regla; regla 12 abierta | Regla 13 nueva: `BigDecimal` es cadena, como en Go. La regla 12 pasa a ser una **lista cerrada**: sólo tiene forma JSON lo que tiene regla; todo lo demás lanza, también los tipos del JDK. Mecanismo: comprobación de forma por tipo dentro de `json`, antes de llamar a Jackson | §5.3 (reglas 12 y 13, «Mecanismo»), divergencia 47, dorado `decimal` en T4 |
| **H2** `AuditRecord` y `MigrationStatus` sin mecanismo; T4 probaba tipos de T7 | `MigrationStatus` **se serializa ya** (dos dorados en T7). `AuditRecord` lanza sin nada propio: lo rechaza la comprobación de forma porque lleva `Actor` y `FieldChange`. Sus negativas pasan a T7; T4 sólo prueba lo que compila en T4 | §5.3, §5.8, §6 (T4, T7), §7.1, divergencias 24 y 48 |
| **H3** La lista de lo aplazado no era la real | La misma lista completa, con la forma que cada tipo tiene en Go, en la divergencia 24, en §10.2 y en `BACKLOG.md`. La propiedad obligatoria ausente sale a una divergencia propia, la 46, y encabeza §9 | §2.2, §2.4, §9, §10.2 |
| Menor (a) | En `application` la salida alternativa es sólo con anotaciones; T4 prueba sobre tipos de prueba propios los cinco patrones de anotación que usará T7 | §5.3 «Salida alternativa», §6 (T4), §8 |
| Menor (b) | Regla 4: `null` en lista o mapa obligatorios se lee como vacío; `null` en un `RawJson` obligatorio es `RawJson("null")` | §5.3 reglas 4 y 11 |
| Menor (c) | `ConsumerTest`: datos completos del evento de prueba, `source` y `occurredAt` siempre presentes; negativa nueva con `data` `{}` | §2.3, §7.1 |

Además, **un defecto que he encontrado al repasar** y que no señaló nadie: la regla 8 decía que los trece tipos de texto salen con `toString()`. Para `Percentage` es falso: en Go `String()` da `"21%"` y `MarshalText` da `"21"` (`vocab/percentage.go:51-54`), y en Java `Percentage.toString()` da `"21%"`. La regla 8 lo corrige (§5.3).

**Comprobado por mí en esta pasada** (leyendo, sin ejecutar Go ni compilar Jackson):

- Las etiquetas y líneas de los tipos aplazados (tabla de la divergencia 24).
- `MigrationStatus` es un struct plano de cinco etiquetas sin `MarshalJSON` (`application/schema.go:31-37`).
- `Envelope.data` no lleva `omitempty` (`application/integration.go:37`).
- `vocab.Decimal` es alias de `shopspring/decimal` v1.4.0 (`vocab/decimal.go:12`, `go.mod:6`) y `ParseDecimal` rechaza el exponente (`vocab/decimal.go:14-16`).
- En Java, `Decimals.toPlain` quita los ceros finales (`stripTrailingZeros().toPlainString()`), `Decimals.parse` rechaza el exponente y `Decimals.equal` compara por valor.
- `panic_test.go:33,35` usa `Data: {}` y `messaging_test.go:135,138` sobres sin datos, origen ni hora.

**No comprobado** (va a §8): nada de la API de Jackson 3 se ha compilado, en particular el patrón de anotaciones de `Envelope`; no he ejecutado Go, así que la forma exacta del decimal de shopspring (comillas, ceros finales, si acepta número y exponente al leer) la decide el dorado.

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

Dependencias entre paquetes (las de `archtest_test.go:43-91`, con una excepción anotada como divergencia 44):

- `domain` y `domain.approval`: sólo JDK e `internal`.
- `json` → `domain`, `domain.vocab`, `domain.approval`, Jackson. **No conoce `application`**: lo que decide si un tipo de aplicación tiene forma es la comprobación genérica de §5.3, que sólo mira clases, paquetes y anotaciones.
- `log`, `trace`, `metrics`, `time`, `cache` → `domain`.
- `application` y `application.authz` → `domain` y **sólo las anotaciones** de Jackson (`jackson-annotations`; nunca `databind` ni el paquete `json`).
- `log.vanilla` → `log`, `trace`, `application`, `internal`. `trace.vanilla` → `trace`, `log`.
- `application.pipeline` → `application`, `authz`, `log`, `trace`, `metrics`, `json`. `application.outbox` → `application`, `log`, `trace`, `metrics`, `json`. `application.messaging` → además `application.outbox`.
- `events*` y `messaging.inprocess` → `application`, `json`.

Ninguna prueba de arquitectura lo vigila en Java: queda en `BACKLOG.md` (§2.4).

---

## 2. Artefactos y patrones de obligado cumplimiento

### 2.1 Convenciones ya fijadas: cómo se aplican

C1–C15 y §1.1–§1.3 de `docs/correspondencias.md` se siguen tal cual. Regla general de traducción que vale para todo §5 y no se repite:

- contexto primer parámetro (C1);
- `NewX` → fábrica estática o constructor según C6;
- `(v, ok)` → `Optional`, `(v, err)` → valor o excepción (C10);
- cadena vacía que significa «no hay» → `Optional` (C4);
- adaptadores `XFunc` desaparecen e interfaces de un método son `@FunctionalInterface` (C11);
- varargs sólo de tipos no genéricos o en `static`/`final` con `@SafeVarargs`, y `List<…>` en métodos de interfaz (C15);
- todo parámetro `null` lanza `NullPointerException` (divergencia 1);
- decimales: `BigDecimal`, texto con `Decimals`, nunca `toString()` ni `equals` (C13).

**C8 se cumple en esta tarea sólo en parte:** la forma en el cable de lo que el alcance usa la fija §5.3; el resto del vocabulario se aplaza y lanza (divergencia 24, decisión de Javier en §10.2).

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
| C22 | Errores como valores | Un error que se entrega es un parámetro `Throwable`; uno que se devuelve, `Optional<…Exception>` más un método que lanza (`Resolution.error()` y `orThrow()`). Una `Validation` que Go recibe para acumular **se sigue recibiendo** (`Ids.parse`) | Punto 14 |
| C23 | Funciones de paquete | Van a una clase final contenedora con el nombre del concepto (`Contexts`, `Outcomes`, `Ids`, `Merged`, `Authz`, `Pipeline`, `Messaging`, `Events`, `Traces`, `Metrics`, `Log`, `Approvals`) | — |
| C24 | Concurrencia | Cada tipo que se comparte entre hilos dice su política en el Javadoc de la clase y en la tabla nueva de §6 de `docs/correspondencias.md`. Las llamadas a código ajeno se hacen sin cerrojo cogido | Asesor 6 |
| §1.4 (nueva) | JSON | Las **trece reglas** del códec de §5.3. «El mismo documento» es igualdad de árbol, no de bytes. Dos diferencias al escribir que no cambian el árbol leído: Java escribe siempre `[]` donde Go escribe `null` para un slice nil, y las claves van en orden alfabético | Asesor 3 y 4; puntos 4 y 5; C8 |

**§3, divergencias nuevas** (a continuación de la 20). La justificación válida es siempre que seguir a Go añade complejidad innecesaria; la columna «Porqué» dice cuál.

| N.º | Divergencia | Porqué | ¿Reproducido? |
|---|---|---|---|
| 21 | Cancelación en forma mínima: no hay canal `Done()`; se espera con `awaitDone`; el plazo se mide con `System.nanoTime()`; `Cancelable` es `AutoCloseable` | Java no tiene `select` sobre canales; un canal propio más un hilo temporizador sería una pieza de concurrencia más para lo que el alcance sólo usa en cuatro sitios | En lo que usa el alcance |
| 22 | `withCorrelationId(ctx, "")` deja el valor ausente (`Context.without`) en vez de guardar la cadena vacía | C4 ya fija que `""` es ausencia; guardar un `Optional` vacío como valor obligaría a cada lector a distinguir «no está» de «está vacío» | Sí: no devuelve nada y tapa la del padre |
| 23 | Tipo de evento explícito (C18). `Registry.decode` comprueba además que el evento decodificado declara el nombre pedido (`IllegalStateException`) | Go saca el nombre de un valor cero del tipo; en Java haría falta reflexión sobre constructores. La comprobación extra detecta un registro mal emparejado, que en Go no puede ocurrir | Más estricto |
| 24 | **JSON por árbol y códec cerrado.** (i) Orden de claves alfabético; `RawJson` se reescribe compacto; los prefijos de los errores de códec no se reproducen: sale `JsonCodecException` con la de Jackson como causa. (ii) **Sólo tiene forma JSON lo que tiene regla** (regla 12); todo lo demás lanza `JsonCodecException` al escribir y al leer, nunca sale con otra forma. (iii) **Aplazados** (lanzan hasta que una tarea les dé regla y dorado): la lista de la tabla siguiente | (i) Reproducir bytes exactos exige reimplementar el escritor de `encoding/json`. (ii) La forma por defecto de Jackson para un tipo sin regla sería un documento distinto del de Go, en silencio; lanzar cuesta una comprobación por tipo. (iii) Cada aplazado necesita su dorado y ningún paquete del alcance lo serializa; `AuditRecord` no se nombra en ninguna regla: lo rechaza (ii) porque sus componentes `Actor` y `List<FieldChange>` son tipos de dominio sin regla, y `FieldChange` lleva además `Object` (`any` en Go). Decisión de Javier (§10.2) | En parte |
| 25 | Idempotencia: la clave lleva el nombre de clase Java (divergencia 6) y la huella es el SHA-256 del JSON canónico de Java. **Un almacén de idempotencia no se comparte entre un servicio Go y uno Java.** `Pipeline.idempotent` recibe `Class<Out>` (C3) y el resultado tiene que ser un tipo no genérico con forma JSON | Igualar la huella exige igualar los bytes de `json.Marshal` (ver 24) y el `%T` de Go no existe en Java; la huella sólo se compara consigo misma dentro de un servicio | No |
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
| 43 | Añadidos sin equivalente en Go (se suman a la divergencia 10): paquete `json`, `RawJson`, `GoJson`, `GoFloat`, `Context.Cancelable`, `Tracer.Started`, `Subscription`, `Meter.Registration`, `Resolution.orThrow`, `Log.setDefault` y `Log.Restore`, `MemoryDirectory.recover`, `Json.requireShape`, `MigrationState` | Cada uno sustituye a algo que Go resuelve con la biblioteca estándar, un retorno doble, una función devuelta o una cadena con constantes | — |
| 44 | `application` y `application.authz` importan las **anotaciones** de Jackson (`com.fasterxml.jackson.annotation`); en Go el paquete de contratos sólo usa la biblioteca estándar (`archtest`, regla 2) | Las etiquetas `json:"…"` de Go son parte de la biblioteca estándar; su equivalente declarativo en Java son anotaciones. La alternativa es un registro central en `json` que conozca cada tipo de aplicación, o una API de registro: más piezas para lo mismo. No entra `databind` ni comportamiento | — |
| 45 | `Ids.parse` exige `T extends Identifier` (Go, `T comparable`) y cuenta como «no se interpreta» sólo `DomainException` e `IllegalArgumentException` del analizador | Java no tiene valor cero de un tipo genérico: `Identifier.isZero()` es la forma existente de preguntarlo. Un error devuelto en Go es en Java una excepción de entrada inválida; cualquier otra es un fallo de programación y sigue su curso | Sí para identificadores |
| **46** | **Una propiedad obligatoria ausente hace fallar la lectura** (`JsonCodecException`); Go deja el valor cero. Consecuencia: un consumidor Java de un productor Go, o de un Java más antiguo, que no envíe un campo obligatorio falla al leer el mensaje. **Añadir un campo a un evento exige declararlo `Optional` o desplegar antes el productor.** No afecta a quitar campos: las propiedades desconocidas se ignoran (regla 10) | Un `record` no tiene valor cero silencioso, e inventarlo (`""`, `0`, `null`) rompe las invariantes de los constructores, que rechazan `null` y validan; hacer opcional cada componente para imitarlo desharía C4 | No (más estricto) |
| **47** | `BigDecimal` en JSON (regla 13): se lee con `Decimals.parse`, que **rechaza el exponente**; shopspring lo admitiría al leer. Al escribir, el texto es `Decimals.toPlain` (sin ceros finales): tras una ida y vuelta la igualdad es `Decimals.equal`, no `equals` | El porqué ya está en la referencia (`vocab/decimal.go:14-16`: `1e100000000` cabe en una petición y obliga a construir un entero de cien millones de cifras); un segundo analizador sólo para JSON sería una pieza más y una puerta a ese ataque. La escala no es contrato (C13) | Más estricto |
| **48** | Un `enum` con texto declarado (`MigrationState`, `ActorKind`, `authz.Outcome`, `approval.Status`) **rechaza al leer un texto desconocido**; en Go son `string` y lo admitirían. `AccessLevel` no: su `parse` nunca falla (lo desconocido es `RESTRICTED`), como en Go | Admitir un texto desconocido en un `enum` exige un valor «otro» en cada uno, que ningún código del alcance sabría tratar | Más estricto |

**Tabla de aplazados (divergencia 24, iii).** Forma en Go leída en el fichero citado.

| Grupo | Tipo | Forma en Go | Referencia |
|---|---|---|---|
| `MarshalJSON` propio | `Money` | `{"amount":"12.50","currency":"EUR"}` y revalida al leer | `vocab/money.go:149-170` |
| | `ValidPeriod` | `{"from":…,"to":…}`, `to` con `omitempty`; revalida al leer | `vocab/period.go:130-150` |
| Structs con etiquetas | `Actor` | `partyId,omitempty`, `name` | `vocab/actor.go:13-14` |
| | `FactReference` | `factId`, `factTypeCode` | `vocab/fact.go:13-14` |
| | `Identification` | `kind`, `country`, `number` | `vocab/identification.go:25-27` |
| | `RegulationSource` | `name`, `description,omitzero`, `countries,omitempty`, `regions,omitempty`, `internalPolicy,omitempty`, `justification,omitzero` | `vocab/regulation.go:66-71` |
| | `AuditStamp` | `createdAt`, `createdBy`, `modifiedAt,omitzero`, `modifiedBy,omitzero` | `traits/audit.go:11-14` |
| | `FieldChange` | `field`, `old,omitempty`, `new,omitempty` (los dos `any`) | `traits/audit.go:73-75` |
| | `FieldError` | `field`, `code`, `message` | `errors.go:66-68` |
| | `Page<T>` | `items`, `total`, `number`, `size`, `totalPages` | `page.go:53-57` |
| Sin `MarshalText` ni etiquetas | `DocumentKind` | `type DocumentKind string`: una cadena | `vocab/identification.go:9` |
| | `LanguageCode` | `struct{ code string }` no exportado: en Go sale `{}`; hoy no viaja | `vocab/language.go:6` |
| | `TagSet` | `struct{ tags []Tag }` no exportado: en Go sale `{}`; hoy no viaja | `vocab/tag.go:54` |
| | `Premises` | campos exportados sin etiqueta: objeto con claves en mayúscula inicial (`Number`, `Qualifier`, `Block`…) | `vocab/premises.go:16-` |
| Por arrastre | `AuditRecord` | struct de doce etiquetas; lleva `Actor` y `[]FieldChange` | `application/ports.go:149-162` |
| Resto | cualquier otro tipo de `domain`, `domain.vocab`, `domain.spec`, `domain.traits` sin regla (`Activation`, `PageRequest`, especificaciones…) | no son contrato de cable en Go | — |

`OutboxMessage`, `IdempotencyEntry`, `Principal`, `Subject` y `ServicePrincipal` no llevan etiquetas `json` en Go: no son contrato de cable y ninguna prueba los serializa.

**Menores de la primera vuelta, dónde quedan** (sin cambios): `approvePermission` con acción mal formada, §5.12; símbolos y divergencias que faltaban, filas C5, 28, 35, 39, 43 y 44; contexto de `Cache`, §5.4; siete campos del `Warn`, §5.11; 20 pruebas en T7, §6; registrador que no lee el contexto, §2.3 y §5.13.

**§2 (símbolo a símbolo):** una tabla por paquete nuevo, con todos los símbolos de §1.3 del análisis. **§4 (pruebas):** la tabla de §2.3 de este plan, y las tablas doradas nuevas en §4.2. **§6 (nueva), contratos de concurrencia:** la tabla de §5.14. **§5 (pendiente):** se quita `domain/approval` y se reescribe la serialización con la lista de aplazados.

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
| | `TestConsumer_InboxMakesRedeliveryHarmless` | `ConsumerTest#inboxMakesRedeliveryHarmless` | Incluye el campo desconocido ignorado. **Adaptación:** Go usa sobres sin datos, origen ni hora para el tipo desconocido y para el sobre sin id (`messaging_test.go:135, 138`); en Java `Envelope` exige `source`, `occurredAt` y `data`, así que esos sobres llevan origen, hora y los datos completos del evento de prueba. Lo que se comprueba no cambia: el tipo desconocido se confirma y el sobre sin id es `ValidationException` |
| | `TestRelay_ThroughTheInProcessBroker` | `MessagingRelayTest#throughTheInProcessBroker` | — |
| `application/messaging/panic_test.go` | `TestConsumer_PanicsAndEnvelopesWithoutIdAreCounted` | `ConsumerTest#panicsAndEnvelopesWithoutIdAreCounted` | El «pánico» es una `IllegalStateException`: se relanza la misma instancia (div. 37). **Adaptación:** Go usa `Data: {}` (`panic_test.go:33, 35`); en Java `{}` no se decodifica en un `record` con componentes obligatorios (regla 10, div. 46) y nunca llegaría al manejador, así que la prueba dejaría de comprobar «se relanza la misma instancia». Los sobres llevan los datos completos del evento de prueba, `source` y `occurredAt`. El sobre sin id se prueba construido y **leído de un JSON con `"id":""`**. Se añade `ConsumerTest#undecodableDataIsCountedAsError`: `data` `{}` → `JsonCodecException`, contada como `error` |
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

- **`pom.xml`:** propiedad `jackson.version` = 3.2.4; en `dependencyManagement`, `tools.jackson:jackson-bom` (`import`); dos dependencias sin versión: `tools.jackson.core:jackson-databind` y `com.fasterxml.jackson.core:jackson-annotations` (se usa directamente en `application`; el auditor comprobó que el BOM la gobierna, 2.22). Nada más: ni plugins ni perfiles.
- **Orden de «Comprobar»:** no cambia (`.\mvnw.cmd -q verify`, JDK 25 en `JAVA_HOME`).
- **`README.md`:** estado del punto 2 del «Orden de trabajo» (aplicación y eventos hechos; repositorios en memoria pendientes).
- **`BACKLOG.md`:**
  - Se quitan `domain/approval` y la cancelación en `Context` (queda «mapear el plazo a los tiempos de espera de JDBC»).
  - La entrada «Serialización» se reescribe: **forma JSON pendiente, hoy lanzan `JsonCodecException`:** `Money`, `ValidPeriod`, `Actor`, `FactReference`, `Identification`, `RegulationSource`, `AuditStamp`, `FieldChange`, `FieldError`, `Page`, `DocumentKind`, `LanguageCode`, `TagSet`, `Premises` y, por arrastre, `AuditRecord`; con la forma de Go de cada uno (la tabla de la divergencia 24) y la nota de que `LanguageCode` y `TagSet` salen `{}` en Go, así que su forma hay que decidirla, no copiarla. `MigrationStatus` **no** está en la lista. De las cinco comprobaciones de §4.1 de correspondencias, las que sigan sin cubrir (T14 las repasa una a una).
  - Se añaden: sustituir los dobles de `src/test/.../testing` por los repositorios en memoria de la tarea siguiente y volver a pasar estas pruebas; pruebas de arquitectura de `archtest` (una prueba propia que lea los `import`; ArchUnit sería dependencia nueva), incluida la regla «`application` sólo anotaciones de Jackson»; `approval.Service.request` comprueba y luego guarda: la carrera la cierra el índice único de la persistencia; `pendingAges` retiene los relays; `IdempotencyLedger` sin implementación ni prueba; `Pipeline.idempotent` con resultados genéricos; jcstress si algún día se aprueba.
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
| **D3. Jackson 3 y códec de trece reglas (§5.3)** | Paquete `json`; anotaciones en `application`, ninguna en `domain` | El contrato con Go se fija con dorados por árbol; el vocabulario de texto y los decimales salen como cadena desde el primer día | HTTP y persistencia reusarán `Json`; la huella de idempotencia depende del orden alfabético: cambiar esa regla invalida los almacenes existentes |
| **D3b. Códec cerrado: lo que no tiene regla lanza (regla 12, div. 24)** | Una comprobación de forma por tipo en `json`, antes de Jackson; ningún valor por defecto de Jackson decide una forma | Un evento generado por Theros con `Money`, `Actor` o un `Duration` falla al registrarse (`Registry.register` llama a `Json.requireShape`) o, si no se registra, al grabarse en el outbox dentro de la unidad de trabajo: se ve al arrancar o en la primera prueba, no en producción con otro JSON | La tarea que traiga cada aplazado sólo añade una regla y su dorado; ningún documento ya escrito cambia de forma, porque hasta entonces no se pudo escribir ninguno. Mientras tanto Theros no puede generar para Java eventos con importes: es lo que Javier decide en §10.2 |
| **D3c. Propiedad obligatoria ausente falla (div. 46)** | `Json.decode` lanza donde Go deja el valor cero | Un consumidor Java es más frágil que uno Go ante un productor que no envía un campo | Regla de evolución de eventos para Theros: campo nuevo = `Optional`, o productor desplegado antes; quitar un campo no rompe (regla 10) |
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
    public static void requireShape(Class<?> type);             // JsonCodecException si el tipo no tiene forma JSON
}
public final class JsonCodecException extends RuntimeException {} // causa: la de Jackson, la del constructor del tipo, o ninguna (tipo sin forma)
```

Un único `JsonMapper` inmutable y compartido (seguro entre hilos). **Ningún valor por defecto de Jackson decide una forma:** antes de llamar a Jackson, `encode` y `decode` pasan el tipo por la comprobación de la regla 12, y sólo llega a Jackson lo que tiene regla.

#### Las trece reglas

1. `record` → objeto; el nombre de la propiedad es el del componente (coincide con la etiqueta de Go), salvo `@JsonProperty`.
2. **Aplanado de `EventMeta`:** si el `record` tiene un componente de tipo `EventMeta`, sus cinco claves van al nivel superior. Se hace sobre el árbol, en `encode` y `decode`. Es el único aplanado (div. 38).
3. **Opcionales, al escribir.** Manda la etiqueta de Go del campo, no el tipo Java: con `omitempty` u `omitzero`, un `Optional`/`OptionalLong` vacío **no escribe la clave** (es el caso por defecto); **sin** ella, la clave se escribe con el valor cero de Go (`""` para texto). En el alcance sólo hay dos claves sin `omitempty` que sean opcionales en Java: `Envelope.id` y `Envelope.subject`, que salen `""` (patrón más abajo). El constructor repasa la etiqueta de Go de **cada** componente opcional que porta y lo dice en su fila de §2 de correspondencias.
4. **Opcionales y nulos, al leer.**
   - Clave ausente, `null`, **cadena vacía `""` para `Optional<String>`** y para un opcional de un tipo de texto (reglas 5, 8, 9, 13), `0` para `OptionalLong` con `omitempty` de Go (`aggregateVersion`) y el UUID todo ceros para `Optional<UUID>` → vacío. Así un documento escrito por Go, que nunca distingue «falta» de «valor cero», se lee igual venga como venga.
   - **`null` en una lista o un mapa obligatorios → vacío.** Go escribe un slice nil como `null` (`grants`, `permissions`, `effectiveOrganizationIds`, `items`).
   - **`null` en un `RawJson` obligatorio** (`Envelope.data`, sin `omitempty`, `integration.go:37`) es el valor JSON `null`: `RawJson("null")`, como `json.RawMessage`. «`null` → vacío» vale sólo para `Optional<RawJson>` (`payload,omitempty`).
   - `null` en cualquier otro componente obligatorio es como ausente: `JsonCodecException` (regla 10).
5. `domain.UUID`, `UuidIdentifier` → cadena canónica; `LongID`, `LongIdentifier` → número. Al leer un identificador con tipo se usa el constructor de un argumento (`UUID` o `long`) de la clase concreta; si no existe, `JsonCodecException`.
6. `Instant` → RFC 3339 en UTC con `Z` y la fracción sin ceros finales (como `time.RFC3339Nano`); al leer, cualquier desplazamiento.
7. `RawJson` → el valor incrustado; al leer, el subárbol reescrito compacto.
8. **Vocabulario de texto del dominio** (los trece tipos que en Go tienen `MarshalText`): cadena con **el texto que escribe `MarshalText` de Go**; al leer, la fábrica desde `String`.
   - `Name`, `Description`, `Remark`, `Tag`, `CountryCode`, `CurrencyCode`, `RegionCode`, `Email`, `Phone`, `URL`, `IBAN`, `Date`: `toString()`; fábrica `of` (`Date.parse`).
   - **`Percentage` es la excepción:** `MarshalText` escribe los puntos sin `%` (`vocab/percentage.go:53-54`) y `toString()` da `"21%"`. Se escribe `Decimals.toPlain(points())` y se lee con `Percentage.of(String)`.
   - Una entrada que la fábrica rechaza es `JsonCodecException` con la excepción de dominio como causa.
9. `approval.Action` y `approval.Status` → cadena (`Action` sin validar al leer, como Go; `Status` con texto desconocido lanza, div. 48).
10. Propiedades desconocidas al leer: se ignoran (`messaging_test.go:121`). **Propiedad obligatoria ausente → `JsonCodecException`** (div. 46).
11. Propiedades en orden alfabético y entradas de mapa ordenadas por clave (determinismo de la huella). Listas siempre `[]`, nunca `null` (Go escribe `null` para un slice nil: anotado en §1.4).
12. **Lista cerrada: tiene forma JSON sólo**
    - `String`, `boolean`, `int`, `long`, `double` y sus envoltorios;
    - `BigDecimal` (regla 13), `Instant` (regla 6), `Optional<X>` y `OptionalLong` (reglas 3 y 4);
    - `List<X>` y `Map<String, X>` con `X` admitido;
    - un `enum` con texto declarado: un método `@JsonValue`, o `approval.Status` (regla 9);
    - los tipos de las reglas 2, 5, 7, 8 y 9: `EventMeta`, `domain.UUID`, `LongID`, las subclases de `UuidIdentifier` y `LongIdentifier` de cualquier paquete, `RawJson`, los trece de texto, `Action`, `Status`;
    - un tipo con un método `@JsonValue` cuyo tipo de retorno esté admitido (`Permission`);
    - un `record`, o una clase final con un `@JsonCreator`, **de fuera de `domain`, `domain.vocab`, `domain.spec` y `domain.traits`**, cuyos componentes (o parámetros del `@JsonCreator`) estén todos admitidos, recursivamente;
    - los `record` de `domain.approval` (`Requested`, `Approved`, `Rejected`, `Cancelled`, `Target`, `State`), registrados uno a uno.

    **Todo lo demás lanza `JsonCodecException`** («type X has no JSON form»), al escribir y al leer. En particular: `Duration`, `LocalDate` y el resto de `java.time`; `byte[]` y cualquier otro array; `float`, `short`, `byte`, `char`, `BigInteger`; `Set` y cualquier otra colección; `Map` de clave no `String`; un `enum` sin texto declarado; `Object`; una interfaz o clase abstracta como tipo de un componente (no hay polimorfismo); una variable de tipo sin resolver o un comodín; y cualquier tipo de los cuatro paquetes de dominio sin regla (la tabla de aplazados de la divergencia 24). Un `record` de dominio nunca sale como objeto por omisión.
13. **`BigDecimal`** (el `vocab.Decimal` de Go, C13) → **cadena JSON** con `Decimals.toPlain` (nunca `toString()`). Al leer: una cadena o un número JSON —shopspring acepta los dos—, tomando el texto del número tal como viene, sin pasar por `double`, y analizándolo con `Decimals.parse`; un exponente lanza (div. 47). Tras la ida y vuelta se compara con `Decimals.equal`.

#### Mecanismo de la regla 12

Una clase con acceso de paquete en `json` (`Shapes`), que `encode` consulta con `value.getClass()`, `decode` con el `Class<T>` pedido y `requireShape` con el tipo que le pasen:

- Recorre el tipo: para un `record`, sus componentes declarados con sus argumentos genéricos (`RecordComponent.getGenericType()`); para una clase con `@JsonCreator`, los parámetros genéricos de ese constructor o fábrica. Resuelve `Optional<X>`, `List<X>` y `Map<String, X>` y sigue por `X`. Corta los ciclos (un tipo en curso se da por admitido).
- Decide con predicados sobre `Class`: está en la lista de escalares; es de un paquete `java.*` fuera de la lista; es de uno de los cuatro paquetes de dominio y no tiene regla; es un `enum` sin `@JsonValue`; es `Object`, interfaz, clase abstracta o variable de tipo.
- Guarda el veredicto (admitido, o el primer tipo rechazado con el camino de componentes hasta él, que va en el mensaje) en un `ClassValue`: una comprobación por tipo, segura entre hilos.
- Sólo usa reflexión del JDK y la presencia de dos anotaciones (`@JsonValue`, `@JsonCreator`). **No depende de la API de `databind`** ni conoce `application`: `AuditRecord` se rechaza porque `Actor` y `FieldChange` son tipos de dominio sin regla, sin que `json` lo nombre.
- `events.Registry.register`, `messaging.Recorder.on`, `Consumer.handle` y `Pipeline.idempotent` llaman a `Json.requireShape` al componer, para que el fallo salga al arrancar y no después de ejecutar.

#### Anotaciones en `application`

Los tipos de `application` cuya forma no sale de las reglas llevan **sólo anotaciones** de `jackson-annotations` en su propio paquete; `domain` y `domain.approval` no llevan ninguna:

- `@JsonProperty("time")` en `Envelope.occurredAt`;
- `@JsonInclude(NON_EMPTY)` en `requestedOrganizationIds`;
- `@JsonValue`/`@JsonCreator` en `Permission`, `ActorKind`, `AccessLevel`, `authz.Outcome` y `MigrationState`;
- `@JsonCreator` en la fábrica privada de `AuthorizationContext` (clase final con constructor privado);
- **`Envelope.id` y `subject`:** `@JsonIgnore` en el accesor `Optional` y un método privado `@JsonProperty("id") String` que devuelve `orElse("")`; la lectura de `""` ya la cubre la regla 4.

#### Criterio de aceptación: dorados (Go 1.27.0 contra `.work/karpo-fw-go`)

`Json.encode(valorJava)` es igual por árbol al fichero y `Json.decode(fichero)` es igual al valor Java (los decimales, con `Decimals.equal`).

**En T4** (tipos que existen en T4):

- `Requested` con y sin carga; `Approved`;
- un evento de prueba con identificador con tipo, `LongID`, instantes con 0, 3, 6 y 9 decimales, y `EventMeta` completa y mínima (sin tipo, id ni versión de agregado);
- `vocab-text-go.json`: un evento de prueba con los trece tipos de texto (`Percentage` incluido: sale sin `%`);
- **`decimal-go.json`:** el evento de prueba con un campo `vocab.Decimal`, una fila por valor: `12.50`, `0`, negativo, entero grande, muchos decimales. **Manda el dorado:** si shopspring escribe `"12.5"` (lo que creo, sin verificar) coincide con `Decimals.toPlain`; si escribiera `"12.50"` o un número sin comillas, T4 ajusta la escritura de la regla 13 al dorado y lo anota. Lectura aparte: el mismo valor como número JSON se lee igual; con exponente lanza.

**En T7** (tipos de `application`):

- `Envelope` completo y `Envelope` con `id` y `subject` vacíos (en el fichero de Go salen `"id":""` y `"subject":""`; en Java se leen como vacíos y se vuelven a escribir igual);
- `ImportProvenance`; `AuthorizationContext` completo y mínimo; `authz.Resolution` permitida y denegada;
- **`MigrationStatus` con y sin `appliedAt`.**

#### Negativas

**En T4**, `JsonCodecException` al escribir y al leer:

- `Money`, `ValidPeriod`, `Actor`, `FieldChange`, directamente;
- `record` de prueba con un componente `Money`, `Duration`, `LocalDate`, `byte[]`, `Object`, un `enum` sin texto, `float`, `Set<String>`, `Map<Integer, String>`, una interfaz, y `List<Money>` (el rechazo atraviesa genéricos);
- el mensaje nombra el tipo rechazado y el camino.

**En T7:** `Json.encode` de un `AuditRecord` (lanza por `Actor`); `Json.decode` de un `MigrationStatus` con estado desconocido (div. 48); lectura de un `AuthorizationContext` con `"grants":null` → lista vacía.

#### Salida alternativa (sin volver al plan)

- **En `json`** (dominio y JDK): si un tipo no se comporta en Jackson 3 como dice este apartado, el constructor escribe para él un serializador y un deserializador explícitos en el módulo.
- **En `application`: sólo con anotaciones** (`@JsonCreator`, `@JsonProperty` sobre un método privado, `@JsonIgnore`, `@JsonValue`, `@JsonInclude`); nunca un serializador, que exigiría `databind` y contradiría la divergencia 44.
- **Segundo escalón para `Envelope`**, si `@JsonIgnore` más método privado no funciona sobre un `record`: regla genérica en `json`; en la pasada por árbol de `encode`, un componente `Optional<String>` marcado `@JsonInclude(ALWAYS)` que esté vacío se escribe `""`. Sigue sin `databind` en `application`.
- Lo que no se puede cambiar son las trece reglas ni los dorados.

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
- `JsonHandler(Appendable out, Level min)`: una línea por registro, un objeto con `time`, `level`, `msg` y cada atributo como clave de primer nivel, en ese orden. Valores: `String` y booleano tal cual; enteros tal cual; `double`/`float` con `GoFloat.json`; no finitos, lo que diga la tabla; `Instant` como en §5.3; `Duration` en nanosegundos; `Throwable` → su mensaje; lo demás, `String.valueOf`. Las cadenas se escapan según RFC 8259, a mano (el paquete no depende de `json`).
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
- Puertos (`ports.go`), con la regla general: `Validatable.validate()` (lanza), `Publisher`, `EventHandler`, `Dispatcher.subscribe(String, EventHandler)` → `Subscription` (`void unsubscribe()`) y la constante `Dispatcher.WILDCARD_EVENT_TYPE`, `EventRecorder.record(ctx, List<Event>)`, `EventDecoder.decode(String, RawJson)`, `record OutboxMessage` (11 componentes; opcionales: `aggregateType`, `aggregateId`, `aggregateVersion` como `OptionalLong`, `correlationId`, `causationId`, `lastError`), `OutboxStore` (`append(ctx, List)`, `pending(ctx, int limit, int maxAttempts)`, `markProcessed`, `markFailed(ctx, id, Throwable cause)`), `IdempotencyStore` (`get` → `Optional<RawJson>`, `put(ctx, key, RawJson, Duration ttl)`), `record IdempotencyEntry`, `IdempotencyLedger` (`find` → `Optional`, `reserve`, `remove`, `purge` → `long`), `IdempotencyKeyed` (`Optional<String> idempotencyKey()`), `enum AuditOperation` con `text()`, `record AuditRecord` (12 componentes; **sin forma JSON** en esta tarea: lleva `Actor` y `List<FieldChange>`, div. 24), `AuditLog`.
- Integración: `IntegrationEvent.integrationEventType()`; `record Envelope(Optional<String> id, String type, String source, Optional<String> subject, Instant occurredAt, Optional<String> correlationId, Optional<String> causationId, RawJson data)`, con `occurredAt` en la clave `time` y con `id` y `subject` **siempre escritos** (`""` si faltan; `""` se lee como vacío: reglas 3 y 4, div. 41; patrón de anotaciones en §5.3); `type`, `source`, `occurredAt` y `data` son obligatorios; `Translator.translate` → `List<IntegrationEvent>`; `MessageSender.send(ctx, List<Envelope>)`; `MessageHandler.handleMessage`; `InboxStore.claim` → `boolean`.
- Esquema y módulos:
  - `enum MigrationState` (`PENDING`, `APPLIED`, `DIRTY`, `MODIFIED`, `UNKNOWN`) con `@JsonValue text()` (los cinco textos de `schema.go:14-20`) y `@JsonCreator` desde texto, que lanza con un texto desconocido (div. 48).
  - `record MigrationStatus(String context, long version, String name, MigrationState state, Optional<Instant> appliedAt)`: **con forma JSON** por las reglas 1, 3 y 6 (`appliedAt` lleva `omitempty` en Go).
  - `SchemaOutdatedException`, `SchemaDirtyException` (`RuntimeException`, mensaje del centinela, con y sin detalle); `SchemaMigrator` (`status`, `migrate` → `List<MigrationStatus>`, `verify` lanza); `Module` (`name()`, `dependencies()`), `Starter`, `Stopper`; `Mapper<S, D>` con `static mapAll(List<S>, Mapper<S, D>)`.
- `Outcomes`: las ocho constantes `String` y `of(Throwable)`, con el orden de `outcome.go:25-45`. El caso «sin error» es la constante `Outcomes.OK`.
- **`Ids.parse`** (`ids.go:16-45`), firma fiel a Go: acumula en la `Validation` de quien llama, para que el error de `ids` se junte con los de otros filtros.

  ```java
  public static <T extends Identifier> Optional<List<T>> parse(
          Validation v, List<String> raw, Function<String, T> parse);
  ```

  - Cada elemento de `raw` se parte por comas; cada trozo se recorta con el recorte de Go (`GoText`, no `String.strip`) y los vacíos se saltan.
  - **«No se interpreta»:** `parse` lanza una `DomainException` (incluye `InvalidIdentityException` y `ValidationException`) o una `IllegalArgumentException`. Cualquier otra excepción sigue su curso (div. 45).
  - **Identidad cero:** `id.isZero()` (div. 45).
  - En cualquiera de los dos casos: `v.add("ids", "format", "invalid id: " + trozo)` **una sola vez, con el primero**, y devuelve `Optional.empty()` sin seguir.
  - Duplicados: por `equals` del valor interpretado, conservando la primera aparición.
  - Más de `MAX_PAGE_SIZE` tras quitar duplicados: `v.add("ids", "range", "at most " + MAX_PAGE_SIZE + " ids")` y `Optional.empty()`.
  - Sin error: `Optional.of(lista inmutable)`, vacía si no había nada. **Nunca lanza por la entrada**; `v`, `raw` o `parse` `null` → `NullPointerException`.
- `Merged` (`MergedParties`; `ids`, `without`, `withoutOptional` reciben `Optional<MergedParties>`), `CompanyToday` (`dateOf`; estáticos `dateOf`, `todayOf`, `orToday` con `Optional<CompanyToday>` y `Optional<Date>`).

### 5.9 `application.authz` y `application.authorization`

- `enum ActorKind`, `enum Outcome` (`ALLOW`, `DENY`, `INDETERMINATE`), `enum AccessLevel` (`FULL`, `READ_ONLY`, `RESTRICTED`; `parse` nunca falla; `canWrite`), todos con `text()`; constantes `REASON_*` en `Resolution`.
- `record Principal(UUID subject, String name, Optional<UUID> partyId, ActorKind kind, Map<String, String> claims)` (permisivo; `complete()` lo dice). `record Request(String credentials, Optional<List<UUID>> requestedOrganizations, Optional<String> correlationId)`. `Authenticator`, `Resolver`, `Directory.subject` → `Optional<Subject>`, `record Subject`, `record Grant`, `record ServicePrincipal`.
- `NoCredentialsException`, `InvalidCredentialsException` (`extends UnauthorizedException`, forma 4, textos de `authz.go:59-61`); `IndeterminateException extends RuntimeException` (texto de `authz.go:154`, con y sin motivo).
- `record Permission(String value)` **sin validar** (punto 2), `WILDCARD`, `Permission.of(context, resource, action)`, `wellFormed()`, `Permission.parse(String)` que lanza `IllegalArgumentException` (es `MustPermission`, div. 35).
- `AuthorizationContext`: clase final con constructor privado, doce accesores e igualdad por valor; `AuthorizationContext.builder(tenantId, subjectId, subjectName, actorKind)` con `actorPartyId`, `globalAdmin`, `grants`, `permissions`, `requestedOrganizations`, `effectiveOrganizations` (si no se llama, se calculan), `policyVersion`, `correlationId`, y `build()`, que aplica las tres invariantes de `context.go:63-89` (`ValidationException`, mismos textos) y normaliza las tres listas a copias inmutables. La lectura desde JSON pasa por una fábrica privada `@JsonCreator` que usa el mismo `build()`: un contexto leído se revalida. `actor()`, `hasPermission`, `canRead`, `canWrite`, `effectiveOrganizations`.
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
- `idempotent`:
  - al componer, `Json.requireShape(resultType)`: un resultado sin forma JSON falla ahí, no después de ejecutar;
  - sin clave pasa;
  - clave = `in.getClass().getName() + ":" + GoText.quote(llamador) + ":" + clave` con el llamador de `idempotency.go:91-100`;
  - huella = `Json.fingerprint(in)` (una petición sin forma JSON lanza antes de `next`);
  - guarda un `record` privado `Stored(String request, RawJson result)`;
  - huella distinta → `RuleViolationException(CODE_IDEMPOTENCY_KEY_REUSED, …)`;
  - el resultado guardado se decodifica con `resultType`; **se guarda después de `next`**.
  - Contrato de concurrencia: no serializa; dos primeras peticiones simultáneas con la misma clave se ejecutan las dos y gana la última escritura.

### 5.11 `application.outbox`, `application.messaging`, `messaging.inprocess`, `events`, `events.inprocess`

- `outbox.Recorder(OutboxStore)`: `record` codifica con `Json.encode`, toma id y hora de la meta y correlación y causalidad del contexto. `Recorders.of(EventRecorder...)`: en orden; el primer fallo corta.
- `outbox.Relay`: `Relay.of(store, decoder, publisher, Options)`, `Relay.forwarder(store, Deliver, Options)`; `record Options(int batchSize, int maxAttempts, Logger logger, Optional<String> name, Tracer tracer, Meter meter)` (`DEFAULTS`: 100, 10, `Log.defaultLogger()`, vacío → `outbox`, no-ops); `@FunctionalInterface Deliver`.
  - `relayOnce(ctx)` → `int`: un fallo de entrega se registra con `Warn` «outbox delivery failed» y **los siete campos** de `outbox.go:238-239` (`outbox`, `message_id`, `event_type`, `attempt`, `correlation_id`, `causation_id`, `error`) y se marca con `markFailed(ctx, id, e)`; no es fallo de la vuelta. Los fallos del almacén al marcar: primero más suprimidos (div. 27).
  - `run(ctx, Duration interval)`: repite `relayOnce` mientras salgan lotes completos y sin fallo; un fallo se registra con `Error` si el contexto sigue vivo; entre tandas `ctx.awaitDone(interval)`; vuelve cuando el contexto termina o interrumpen (div. 28).
  - Entrega: span `PRODUCER` con raíz nueva y los atributos de `outbox.go:208-227`; contador `karpo.outbox.relayed`.
  - Edad del pendiente más antiguo: mapa estático por (identidad del `Meter`, nombre) con un grupo de relays; un solo indicador por grupo; no se registra si el `Meter` es `Meter.noop()`; cada lectura usa `Context.root().withTimeout(2 s)` en un `try` y el reloj del dominio; fallo → -1, vacío → 0.
- `application.messaging`: `Messaging` (`validType`, `envelope(source, OutboxMessage)`, `relay(source, store, sender, Relay.Options)` que pone `source` como nombre si las opciones no traen uno, `lag(Envelope)`, `OUTCOME_DUPLICATE`, `OUTCOME_IGNORED`); `Recorder(source, store)` con `use(Translator)` y `on(String eventType, Class<E>, …)`, listas `CopyOnWriteArrayList` (div. 30), primero los del tipo y después los generales; `Consumer(name, inbox, uow)` con `handle(String type, Class<E>, …)`, `types()` (copia), `withTelemetry(Logger, Tracer, Meter)` y `handleMessage` según `messaging.go:210-250`:
  - sin manejador: cuenta `ignored` bajo `other` y vuelve;
  - **sin id —`env.id()` vacío, que es también lo que se lee de `"id":""`—: `ValidationException` contada**;
  - reclamación y manejador en la misma unidad de trabajo;
  - **`data` que no se decodifica en la clase registrada** (por ejemplo `{}` con componentes obligatorios): `JsonCodecException`, contada como `error` y relanzada; la reclamación del inbox se deshace con la unidad de trabajo;
  - cualquier excepción cierra el span, cuenta `error` y se relanza la misma instancia.
  - Histograma `karpo.messaging.lag` con los once cubos.
- `messaging.inprocess.Broker` (`new Broker()`): `subscribe(String consumer, MessageHandler, String... types)` → `Subscription` cuya baja quita **todas** las suscripciones de ese nombre; `send` copia la lista bajo cerrojo de lectura, llama sin cerrojo y no mira el contexto; cada fallo se envuelve en `DeliveryException` (`consumer %s, message %s (%s): ` + mensaje; causa: la original; el id ausente se escribe vacío); se lanza la primera con las demás suprimidas.
- `events`: `Events.subscribe(Dispatcher, String type, Class<E>, …)` → `Subscription` (un evento de otra clase → `IllegalStateException`); `Registry` (`register(String type, Class<E>)`, que llama a `Json.requireShape`; `decode` con `UnsupportedException` para el tipo desconocido —mismo texto— y la comprobación de la div. 23; `static encode(Event)`), con `ConcurrentHashMap`.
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

Los eventos de los dobles y de las pruebas sólo llevan tipos con forma JSON (regla 12). El agregado de `OrchestratorAuditTest` usa `Money` en su estado, no en sus eventos: la auditoría se guarda en `MemoryAuditLog` como objetos, sin pasar por `Json`.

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
| `Json` | Un `JsonMapper` inmutable; veredictos de forma en un `ClassValue` | Uso concurrente | — |
| Manejadores de log | Un `append` por línea bajo cerrojo | Líneas enteras | Orden entre hilos |
| `Host`, agregados, `Orchestrator` sobre un mismo agregado | Confinados a un hilo | — | Uso concurrente |
| `approval.Service.request` | Ninguna | — | Dos peticiones simultáneas pueden guardar las dos (lo cierra la persistencia) |

---

## 6. Reparto en tareas

**Orden, en serie:** T1 → T2 → T3 → T4 → T5 → T6 → T7 → T8 → T9 → T10 → T11 → T12 → T13 → T14. **Cada tarea termina con `./mvnw -q verify` en verde** (JaCoCo 80 % por paquete), y el orden lo permite: ninguna prueba ni clase de una tarea usa nada de una tarea posterior (columna «Depende de», que incluye lo que usan las pruebas). En particular, T4 sólo prueba tipos de `domain`, `domain.vocab`, `domain.traits`, `domain.approval` y tipos de prueba propios; todo lo que nombra un tipo de `application` se prueba en T7.

**Paralelo posible, sólo para escribir:** {T2, T3, T5, T6} tras T1, y {T12, T13} tras T11, tocan paquetes distintos y no dependen entre sí. Maven no admite dos ejecuciones a la vez en el mismo árbol (`target/` es compartido y un paquete a medio escribir rompe la compilación de todos), así que las ejecuciones de Maven las serializa el constructor. Si eso complica, en serie: el resultado es el mismo.

**Común a todos los briefs:** leer `CLAUDE.md`, `docs/correspondencias.md` §1 y este plan (§2.2, §5 del paquete y §7); leer el Go sólo en `.work/karpo-fw-go`; no traducir código de la biblioteca estándar de Go; español en comentarios y Javadoc, inglés en identificadores; cada tipo compartido entre hilos, con su política en el Javadoc; compila con `-Xlint:all` y `failOnWarning` (clases finales o constructores que no llamen a métodos sustituibles; `try (var _ = …)` para recursos sin usar); las tablas doradas se generan con un programa de Go desechable **fuera del repositorio** y se guardan en `src/test/resources/io/github/jhermoso/karpo/fw/<paquete>/`; no tocar `pom.xml` (salvo T4) ni `docs/` (salvo T14). Cada tarea devuelve: ficheros creados, las filas de §2 y §4 de correspondencias de sus paquetes (con la etiqueta JSON de Go de cada componente opcional), y la salida de sus comprobaciones. **Se comprueba** con `./mvnw -q verify` (sin salida) y con PIT de sus paquetes (§7.2), todo con JDK 25 en `JAVA_HOME`.

| Tarea | Qué y dónde | Depende de | Modelo y esfuerzo | Por qué |
|---|---|---|---|---|
| **T1** | `domain`: `Context` (§5.1), las tres excepciones, `RawJson`; `internal.GoJson` con `json-valid-go.tsv`; **`testing.Threads`**. Pruebas: `ContextTest` ampliada (valores, `without`, cancelar padre e hijo, plazo, causa que no cambia, `close`, `awaitDone` despertado desde otro hilo e interrumpido), `RawJsonTest`, `GoJsonTest` | — | opus, alto | Estado compartido entre hilos y base de todo lo demás |
| **T2** | `time`, `time.fake`, `time.real`, `cache`, `cache.memory` (§5.4). Pruebas: las 4 de Go, `RealClockTest`, `MemoryCacheThreadsTest` (§7.1) | T1 | sonnet, medio | Porte corto y mecánico con el diseño cerrado |
| **T3** | `domain.approval` (§5.2). Pruebas: las 8 de Go más negativas de `Action.parse`, `segments()` y cada comprobación de `create` | T1 | sonnet, alto | Mecánico, pero el orden de las validaciones y los mensajes son contrato |
| **T4** | `pom.xml` (§2.4) y `json` (§5.3): las trece reglas, `Shapes`, `requireShape`. Dorados de T4 (eventos de aprobación, evento de prueba, `vocab-text-go.json`, `decimal-go.json`). Pruebas: `JsonGoldenTest`; `JsonTest` (las trece reglas una a una, con la regla 4 completa: `""`, `null` en lista, mapa y `RawJson` obligatorio y opcional); `ShapesTest` (las negativas de T4 de §5.3, el mensaje con el camino, ciclos, uso concurrente); y **`JsonAnnotationsTest`, sobre tipos de prueba propios en `src/test` de `json`, con los cinco patrones que usará T7:** (1) `@JsonIgnore` en un accesor `Optional` más método privado `@JsonProperty` que escribe `""`; (2) `@JsonValue` y `@JsonCreator` en un `enum`; (3) `@JsonProperty` de renombrado en un componente de `record`; (4) `@JsonInclude(NON_EMPTY)` en una lista; (5) clase final con constructor privado y `@JsonCreator`. Si (1) no funciona sobre un `record`, T4 implementa el segundo escalón de §5.3 y lo anota | T1, T3 | opus, alto | Lo único sin compilar del plan: cierra la API real de Jackson 3 contra los dorados y los patrones de anotación, y aplica la salida alternativa si hace falta |
| **T5** | `log` (contrato y `Log`), `trace`, `trace.vanilla` (§5.5 sin `vanilla`, §5.6); **`testing.CapturingLogger`**. Pruebas: las 9 de Go de `trace` y `trace.vanilla` (`LogExporterTest` con `CapturingLogger`), `LogTest` (por defecto, `setDefault` y restaurar, `discard`, con hilos), exportación concurrente | T1 | sonnet, alto | Mucho detalle observable pero diseño cerrado |
| **T6** | `metrics`, `metrics.vanilla`, `internal.GoFloat` con `float-g-go.tsv` y `prometheus-go.txt` (§5.1, §5.7). Pruebas: las 7 de Go, `GoFloatTest` (los dos formatos), saneado y bordes de `add`/`record` | T1 | sonnet, alto | Formato exacto fijado por tablas; dos pruebas con hilos ya definidas en Go |
| **T7** | `application` (raíz), `application.authz`, `application.authorization` (§5.8, §5.9) con los dorados de T7 (los dos `Envelope`, `ImportProvenance`, contexto y resolución, **los dos `MigrationStatus`**) y `policy-version-go.tsv`. Pruebas: las **20** de Go de esos paquetes (9 + 9 + 2); las negativas de T7 de §5.3 (`AuditRecord` lanza, estado de migración desconocido, `"grants":null`); y propias de `Handler.chain`, `Outcomes`, `Contexts`, `Merged`, `CompanyToday`, `Mapper`, las excepciones de esquema, `MemoryDirectory` con hilos. Las anotaciones son las cinco ya probadas en T4; `application` no importa `databind` | T4 | opus, medio | El paquete más grande y con más decisiones de forma (invariantes, anotaciones JSON); el diseño está cerrado, de ahí el esfuerzo medio |
| **T8** | `log.vanilla` (§5.5) con `slog-text-go.tsv` y `slog-json-go.tsv`. Pruebas: las 6 de Go, emparejado de argumentos, comillas, flotantes, filtro de nivel, `forService`, líneas enteras con hilos, y `trace.vanilla.LogExporterJsonTest` | T5, T6, T7 | sonnet, alto | Formato fijado por tablas |
| **T9** | `events`, `events.inprocess`, `messaging.inprocess` (§5.11). Pruebas: las 4 de Go, `BrokerTest` propio (Go no tiene), `BusThreadsTest`, `BrokerThreadsTest`, `RegistryTest` con hilos y con el registro de una clase sin forma JSON | T4, T7 | opus, alto | Concurrencia: una de las dos prioridades de Javier |
| **T10** | Dobles de `testing` (§5.13: almacén, repositorio, outbox, inbox, idempotencia, auditoría, `Widget`, `Harness`) con `MemoryStoreTest` | T2, T7, T9 | sonnet, alto | Sin ellos no hay 29 pruebas; tienen que ser seguros entre hilos |
| **T11** | `application.outbox` **y** `application.orchestration` (§5.11, §5.12), y el fixture `testing.AppFixture`. Pruebas: las 11 de Go (4 + 7), `run`, `Relay.Options`, `Recorders`, `RelayThreadsTest`. Se escribe el código de los dos paquetes y el fixture antes que sus pruebas | T5, T6, T8, T9, T10 | opus, alto | Outbox con hilos, estado global y telemetría; van juntas porque las pruebas de cada una usan a la otra a través del fixture |
| **T12** | `application.messaging`, `application.hosting`, `application.approval` (§5.11, §5.12). Pruebas: las 16 de Go (5 + 1 + 10) con las adaptaciones de §2.3, `lag`, sobre con `"id":""`, sobre con `data` `{}`, `approvePermission` mal formada, negativas de `Host.of` | T3, T8, T9, T10, T11 | sonnet, alto | Mecánico con dobles y outbox ya hechos |
| **T13** | `application.pipeline` (§5.10). Pruebas: las 9 de Go (con `AppFixture`, `CapturingLogger` y `VanillaLogger`), negativas (incluido `idempotent` con un tipo de resultado sin forma JSON, que falla al componer), `IdempotentThreadsTest` | T5, T6, T8, T10, T11 | opus, alto | Idempotencia con hilos y el middleware con más ramas |
| **T14** | Cierre, por el propio constructor: `verify` completo, repaso de PIT, `docs/correspondencias.md` (§2.2: convenciones, símbolos, divergencias 21–48 con su porqué y la tabla de aplazados, tabla de pruebas, tablas doradas, §6 de concurrencia, mutantes explicados), `README.md`, `BACKLOG.md`, enlaces relativos | todas | el de la sesión | Coordina y redacta; no delega la coherencia del documento |

Suma de pruebas de Go por tarea: 4 + 8 + 9 + 7 + 20 + 6 + 4 + 11 + 16 + 9 = 94.

---

## 7. Pruebas

### 7.1 Unitarias, negativas y con hilos

- **Portadas:** las 94 de §2.3.
- **Propias donde Go no tiene** (JaCoCo exige 80 % por paquete y PIT se lanza con las pruebas del propio paquete): `Broker`, `events.Registry`, `Log`, `Meter.noop`, `Handler.chain`, `Outcomes`, `Merged`, `CompanyToday`, `Mapper`, `Relay.run`, `Relay.Options`, `Recorders`, `Messaging.lag`, `forService`, `standard`, `RealClock`, excepciones de esquema.
- **Negativas (cada entrada inválida lanza su excepción, con sus datos):**
  - dominio y aprobaciones: cada una de las siete validaciones de `Request.create` y los cuatro códigos de regla; `Action.parse`; `RawJson` vacío;
  - trazas: `SpanContext` mal formado y los 15 casos de `parseTraceParent`;
  - autorización: las tres invariantes de `AuthorizationContext`; `Resolution` incoherente; `Permission.parse`;
  - `Host.of` (duplicado, desconocido, ciclo);
  - `Registry.decode` (tipo desconocido, JSON roto, nombre que no coincide) y `Registry.register` de una clase sin forma JSON;
  - **códec, en T4:** `Json.decode` con propiedad obligatoria ausente, con `null` en un componente obligatorio, con tipo sin constructor, con texto de vocabulario que la fábrica rechaza y con decimal con exponente; `Json.encode` y `Json.decode` de `Money`, `ValidPeriod`, `Actor`, `FieldChange` y de los `record` de prueba de §5.3 (`Money`, `Duration`, `LocalDate`, `byte[]`, `Object`, `enum` sin texto, `float`, `Set`, `Map` de clave no `String`, interfaz, `List<Money>`);
  - **códec, en T7:** `AuditRecord` lanza; `MigrationStatus` con estado desconocido; `"grants":null` se lee como lista vacía (positiva, junto a las anteriores);
  - `idempotent` con huella distinta, con registro guardado corrupto y con tipo de resultado sin forma JSON;
  - consumidor: sobre sin id, construido y leído con `"id":""`; sobre con `data` `{}` → `JsonCodecException` contada como `error`;
  - nombre de métrica reusado con otro tipo;
  - `Ids.parse` (formato, cero, rango; que acumula en una `Validation` que ya traía otro error; que una `IllegalStateException` del analizador se propaga);
  - `null` en cada operación pública (una prueba por tipo).
- **Con hilos** (todas con `Threads.race`, `@Timeout(10)`, sin `sleep`; afirman sólo lo que el contrato de §5.14 garantiza):
  - `BusThreadsTest`: 8 hilos × 1.000 publicaciones con 4 suscriptores estables → cada uno cuenta 8.000; altas y bajas durante la publicación sin excepción, y tras volver la baja y terminar los hilos, una publicación más no llega al dado de baja; el manejador corre en el hilo que publica; un manejador que suscribe y da de baja no se bloquea.
  - `BrokerThreadsTest`: lo mismo con `send`; la baja quita todas las suscripciones del nombre.
  - `MemoryCacheThreadsTest`: la de Go (50 hilos); y la ventana cerrada, **determinista**: un reloj de prueba cuyo `now()` hace un `set` nuevo de la misma clave mientras `get` evalúa la entrada caducada → el valor nuevo sigue ahí.
  - `RelayThreadsTest`: 4 hilos con `relayOnce` sobre 200 mensajes → todos entregados al menos una vez y marcados, la suma devuelta es igual al número de marcados con éxito; 8 hilos con `Recorder.record`, cada uno en su unidad de trabajo → ningún mensaje perdido e ids únicos; `run` vuelve al cancelar el contexto desde otro hilo; varios hilos crean relays con el mismo `Meter` y nombre → una sola serie del indicador.
  - `IdempotentThreadsTest`: 8 hilos, misma clave y misma petición → ninguna excepción, entre 1 y 8 ejecuciones, y una llamada posterior devuelve lo guardado sin ejecutar; misma clave con peticiones distintas → cada llamada o ejecuta o lanza `RuleViolationException` con `idempotency.key_reused`, nunca un fallo de códec; claves distintas → exactamente 8 ejecuciones.
  - Menores: las dos de métricas de Go, `Recorder` de trazas, `FakeClock`, `MemoryDirectory`, `events.Registry`, `Consumer.handle` durante `handleMessage`, `Log.setDefault`, líneas enteras del manejador de log, `Context` cancelado desde otro hilo, `Json.encode` y `Json.requireShape` concurrentes.

### 7.2 Mutación (PIT), paquete a paquete, en segundo plano

```
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=io.github.jhermoso.karpo.fw.<paquete>.*" "-DtargetTests=io.github.jhermoso.karpo.fw.<paquete>.*" "-DexcludedClasses=io.github.jhermoso.karpo.fw.<paquete>.<subpaquete>.*"
```

- Un paquete con subpaquetes los excluye con `-DexcludedClasses` (separados por comas) y se miden aparte: `domain` (excluye `spec`, `vocab`, `traits`, `approval`), `application` (sus ocho), `events` (`inprocess`), `time`, `cache`, `log`, `trace`, `metrics` (su subpaquete).
- Paquetes a mutar: `domain` e `internal` (sólo importa lo nuevo), `domain.approval`, `json`, `time.fake`, `time.real`, `cache.memory`, `log`, `log.vanilla`, `trace`, `trace.vanilla`, `metrics`, `metrics.vanilla`, `application` y sus ocho subpaquetes, `events`, `events.inprocess`, `messaging.inprocess`. `time` y `cache` sólo tienen interfaces. Los dobles de `testing` no se mutan.
- Criterio de §5 de la forma de trabajo: superviviente sin explicar impide aprobar; `NO_COVERAGE` cuenta como superviviente; los equivalentes se explican uno a uno en §4.3 de correspondencias; un `TIMED_OUT` se repite con `-DtimeoutFactor=4 -Dthreads=1` y se enumera. Los mutantes de sincronización (quitar un cerrojo) suelen ser equivalentes para una prueba no determinista: se explican como tales, no se «matan» con pruebas frágiles.

### 7.3 Diferenciales (tablas doradas, Go 1.27.0)

| Tarea | Ficheros |
|---|---|
| T1 | `json-valid-go.tsv` |
| T4 | eventos de aprobación (`Requested` con y sin carga, `Approved`), evento de prueba, `vocab-text-go.json`, **`decimal-go.json`** |
| T6 | `float-g-go.tsv` (dos formatos), `prometheus-go.txt` |
| T7 | los dos `Envelope`, `ImportProvenance`, `AuthorizationContext` completo y mínimo, `Resolution` permitida y denegada, **`MigrationStatus` con y sin `appliedAt`**, `policy-version-go.tsv` |
| T8 | `slog-text-go.tsv`, `slog-json-go.tsv` |

Cada prueba recorre todas las filas. Se listan en §4.2 de correspondencias con qué ejecuta cada una en Go.

---

## 8. Riesgos y lo no comprobado

- **Jackson 3 no se ha compilado.** Lo que sé de su guía de migración (paquete `tools.jackson`, `Optional` y `record` en el núcleo, excepciones no comprobadas, `JsonMapper.builder()`) no está verificado aquí. T4 cierra el riesgo **porque prueba, sobre tipos de prueba propios, cada regla y los cinco patrones de anotación que usará T7**, no porque compile `application`. El punto más dudoso es `@JsonIgnore` en el accesor de un componente de `record` más un método privado `@JsonProperty`: es opinión del asesor, sin compilar, y por eso tiene segundo escalón en §5.3. Si aun así no saliera, T4 para y lo dice (la alternativa es la 2.23.0, decisión de Javier).
- **La regla 12 no depende de Jackson:** la comprobación de forma es reflexión del JDK. El riesgo ahí es de diseño, no de API: un tipo legítimo que la lista deje fuera se descubre porque lanza, y añadirlo es una regla más.
- **La forma exacta del decimal de shopspring** (que escriba entre comillas y sin ceros finales; que al leer acepte número y exponente) la doy de memoria. Manda `decimal-go.json`; §5.3 dice qué se ajusta si difiere.
- **No he ejecutado Go.** El umbral 6 de `'g'` sale de la lectura del auditor de `ftoa.go`; que el manejador JSON de `slog` formatee como `encoding/json` y qué hace con los no finitos, de lo que dice el auditor y de mi memoria de `slog`. Mandan las tablas; lo que no cubran se anota como no contractual.
- **Que los `toString()` de doce tipos de `domain.vocab` den el mismo texto que el `MarshalText` de Go** lo doy por portado en la tarea del dominio (C8); sólo he leído el de `Percentage`, que difiere y tiene regla propia. Lo comprueba `vocab-text-go.json`. Si otro difiere, T4 lo trata como `Percentage` (texto propio en la regla 8), lo anota y no toca el dominio.
- **Valor cero de un tipo de texto obligatorio:** Go escribe `""` para un `Name` o un `Phone` cero; en Java la fábrica lo rechazará al leer (`JsonCodecException`). Es la divergencia 46 vista desde otro lado; si el dorado enseña un caso que el alcance necesite, se anota.
- **PIT con pruebas de hilos:** no sé cuánto tarda ni si da resultados estables.
- **`HttpServer` del JDK** y la cabecera `Content-Type` tal como la compara la prueba: sin comprobar.
- **La forma JSON de `LongIdentifier`** en Go: la fija el dorado.
- **Compilar con `-Xlint:all`** código con `com.sun.net.httpserver` y `java.lang.management`: no espero avisos, sin comprobar.
- Los dobles reproducen lo que las pruebas observan, no `persistence/memory` entero.

---

## 9. Desviaciones del contrato (se informan a Javier)

Las divergencias 21–48 de §2.2, cada una con su porqué. Las que cambian comportamiento observable y conviene que conozca, por orden de importancia:

1. **46 — Una propiedad obligatoria ausente hace fallar la lectura.** Go deja el valor cero. Un consumidor Java de un productor Go, o de un Java más antiguo, que no envíe un campo obligatorio falla al leer el mensaje. Añadir un campo a un evento exige declararlo `Optional` o desplegar antes el productor.
2. **24 — Códec cerrado y vocabulario aplazado.** Lo que no tiene regla lanza: `Money`, `ValidPeriod`, `Actor`, `FactReference`, `Identification`, `RegulationSource`, `AuditStamp`, `FieldChange`, `FieldError`, `Page`, `DocumentKind`, `LanguageCode`, `TagSet`, `Premises`, `AuditRecord`, y cualquier tipo del JDK fuera de la lista (`Duration`, `LocalDate`, `byte[]`…).
3. **47 y 48 — Lecturas más estrictas:** un decimal con exponente y un texto desconocido en un `enum` lanzan.
4. **28** — `Relay.run` vuelve con normalidad y espera un intervalo fijo.
5. **26** — Los textos de contexto no se añaden y tres fronteras cuentan como `error`.
6. **25** — Un almacén de idempotencia no se comparte entre Go y Java.
7. **29** — La caché cierra la ventana.
8. **31–33** — Log propio sin `slog`, hora en UTC, indicadores `jvm.*`.
9. **35** — `AuthorizationContext` siempre validado.
10. **38** — Eventos de aprobación planos; mismo JSON.
11. **44** — `application` importa las anotaciones de Jackson.

Convenciones nuevas que Theros tiene que seguir al generar (informativo): `AuthorizationContext` en vez de `Context` en `authz`; constante `TYPE` y registro con nombre y clase (C18); `create`/`reconstitute` (C16); `Options` con `withX` (C17); `Ids.parse` con la `Validation` de quien llama; eventos sólo con tipos de la regla 12; campo nuevo de un evento, `Optional`.

---

## 10. Decisiones para Javier

Ninguna bloquea: si no dice otra cosa, se aplica la recomendada.

1. **Línea de Jackson:** 3.2.4 (`tools.jackson`, recomendada) o 2.23.0 (`com.fasterxml`). Fija qué arrastrará todo servicio generado por Theros.
2. **La forma en el cable (cambia C8, que la asignaba entera a la tarea que trajera Jackson).** Tiene dos mitades:
   - **Qué entra y qué se aplaza.** Recomendado: entran ya los identificadores, los instantes, los decimales, `EventMeta`, `RawJson`, los trece tipos de texto del vocabulario (incluidas `Date` y `Percentage`), aprobaciones, `Envelope`, autorización y `MigrationStatus`. **Se aplazan, y hasta entonces lanzan en vez de salir con otra forma:** `Money`, `ValidPeriod`, `Actor`, `FactReference`, `Identification`, `RegulationSource`, `AuditStamp`, `FieldChange`, `FieldError`, `Page`, `DocumentKind`, `LanguageCode`, `TagSet`, `Premises` y, por arrastre, `AuditRecord`. Consecuencia: hasta esa tarea, Theros no puede generar para Java eventos con importes, actores ni periodos. Alternativa: traerlos ahora (una tarea más, con un dorado por tipo y la decisión de qué forma dar a `LanguageCode` y `TagSet`, que en Go salen `{}`).
   - **La propiedad obligatoria ausente falla al leer** (divergencia 46) en vez de dejar un valor cero. Alternativa: hacer opcional todo componente, que deshace C4; no la recomiendo.
3. **`Relay.run` vuelve con normalidad** al cancelarse (divergencia 28) en vez de terminar siempre lanzando, como haría el porte literal.

## 11. Consultas al asesor

Ninguna.

## Para comprobarlo al terminar la construcción

Con JDK 25 en `JAVA_HOME`:

```
.\mvnw.cmd -q verify
```

No debe imprimir nada y debe terminar con código 0.
