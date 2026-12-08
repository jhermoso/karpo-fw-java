# Análisis — tarea «aplicacion» (rehecho con los hallazgos del auditor)

Rama `carril/aplicacion`. Referencia leída sólo en `.work/karpo-fw-go` (`git rev-parse HEAD` = `73b0cb00dc385b0d78bfd00878421dfe608c00c0`, árbol limpio). Las rutas de Go son relativas a `.work/karpo-fw-go/pkg/`; las de Java, a `src/main/java/io/github/jhermoso/karpo/fw/`.

**Resultado:** el alcance son 4.860 líneas de Go sin pruebas y **94 pruebas** en 25 ficheros. Ninguna necesita una dependencia nueva. Las ocho dudas de diseño tienen recomendación del asesor (§3.1); quedan catorce puntos más que el planificador tiene que cerrar (§3.3). No hay consultas pendientes.

**Qué cambia respecto a la entrega anterior** (lo demás lo dio por comprobado el auditor y no se ha tocado):

- §1.3 lista ahora cada interfaz con sus métodos y cada struct con sus campos, con líneas, y añade los símbolos que faltaban (`FieldRequest`/`FieldOutcome`, las cinco `Kind*`, `NewMemoryDirectory`).
- §1.3 describe con líneas `trace/vanilla.Tracer.Start`, `Resolver.Resolve`, `auditRecord` y `metrics/vanilla`.
- `log/vanilla` tiene apartado propio (§1.3), fuente (§2) y convención por fijar (§3.3, punto 12).
- Corregida la frase sobre `schema.go` (§1.4, hecho 3).
- La divergencia de `Relay.Run` pasa a §3.3 (punto 13) como opinión mía, y sale de §5 como hecho.
- Las tres precisiones no bloqueantes están en §3.3 (puntos 5 y 14) y en §4.

---

## 1. Situación de partida

### 1.1 Este repositorio (hechos)

- **Código:** 161 ficheros Java, todos en `domain`, `domain.spec`, `domain.vocab`, `domain.traits` e `internal`. No existe ningún paquete de aplicación, eventos, tiempo, caché, mensajería ni observación.
- **`pom.xml`:** una sola dependencia, `junit-jupiter` 5.14.5 en pruebas. **Jackson no está** (está aprobado en `CLAUDE.md`). Compila con `-Xlint:all,-serial` y `failOnWarning`; las pruebas corren con región turca; JaCoCo 0.8.16 exige 80 % de líneas **por paquete**; PIT 1.30.2 sin fase ligada.
- **Línea base:** `./mvnw -q verify` con JDK 25.0.5 en `JAVA_HOME` termina con código 0 y sin salida (lo reejecutó también el auditor). El `java` del PATH es el 11: hay que fijar `JAVA_HOME`.
- **Apoyos que ya existen:**
  - `domain/Context.java`: final, inmutable, cadena de padres, sólo valores (`with`, `get`, `Key<T>` por identidad). `with` rechaza `null`. No hay cancelación ni plazo.
  - `domain/UnitOfWork.java`: `void run(Context, Consumer<Context>)`. No devuelve valor.
  - `domain/Event.java`, `EventMeta` (record con `Optional`), `DomainClock` (`now()`, `set()` con `Restore`), `AggregateRoot.markPersisted`, `Auditable.stamp`, `Snapshotter`, `FieldChange.diff`, `Validation` (`add`, `require`, `error()`), `UuidIdentifier`, `Actor` (`SYSTEM`, `isSystem()`), `GoText.quote`.
- **Memoria anterior:** `docs/trabajo/dominio/`. `docs/trabajo/aplicacion/` sólo tiene `00-cuestionarios.md`.
- **`BACKLOG.md`** tiene pendientes que esta tarea toca: `pkg/domain/approval`, cancelación y plazo en `Context`, y la serialización con Jackson (cinco comprobaciones JSON de `docs/correspondencias.md` §4.1).

### 1.2 Convenciones ya fijadas que aplican (`docs/correspondencias.md` §1)

| Convención | Cómo cae en esta tarea |
|---|---|
| C1 contexto explícito, primer parámetro | Todas las operaciones del alcance. La fila ya prevé añadir cancelación y plazo como métodos nuevos |
| C2 y §1.1 excepciones | Formas (1)–(4). Forma (4) para `ErrNoCredentials`, `ErrInvalidCredentials` (`authz/authz.go:59-61`) y `ErrPending` (`domain/approval/approval.go:130`). Las excepciones de dominio no se envuelven |
| C3 y §1.2 `Class<T>` | Tres sitios sin valor del que sacar el tipo: registro de eventos, `Observed` (`observed.go:34-35`) e `Idempotent`, que decodifica el resultado guardado en `Out` (`idempotency.go:68`) |
| C4 ausencia | Cada cadena vacía que significa «no hay» pasa a `Optional` (canal, correlación, causalidad, `LastError`, motivo, grupo, `AppliedAt`…) |
| C6 fábricas | `NewX`/`MustX` → `X.of`. No dice nada de fábricas de agregados (§3.3, punto 7) |
| C10 retornos dobles | `(valor, ok)` → `Optional`; `(valor, error)` → valor o excepción. `RelayOnce` devuelve las dos cosas; `Directory.Subject` y `IdempotencyLedger.Find` devuelven tres |
| C11 adaptadores de función | Desaparecen `HandlerFunc`, `EventHandlerFunc`, `TranslatorFunc`, `MessageHandlerFunc`, `ResolverFunc` |
| C14 tiempo | `time.Time` → `Instant`, `time.Duration` → `Duration`. `pkg/time.Clock` tiene además `Since` y `Sleep` (§3.3, punto 8) |
| C15 varargs | Los del alcance son `...string`, `...any`, `...float64` y de tipos concretos: no dan aviso de contaminación |
| Divergencia 1 (b) | `Publish(nil)` (`events/inprocess/bus.go:54-56`), `Allowed(nil)` (`authz/authz.go:122-124`) y `WithContext(nil)` del logger (`log/vanilla/vanilla.go:104-106`) → `NullPointerException` |
| Divergencia 2 | `errors.Join` no tiene equivalente: hay que resolverlo en Bus, Broker, Host, `afterCommit` y `RelayOnce` |
| Divergencia 6 | Donde Go escribe `%T` sale el nombre de clase Java: etiqueta `request` y clave de idempotencia |
| §1.3 cadena de herramientas | PIT corre con región turca y resuelve el `argLine` |

### 1.3 Qué hace `karpo-fw-go` en el alcance

Tamaños (`wc -l`, sin `_test.go` ni `internal/`): application 2.803, domain/approval 343, events 165, time 109, cache 121, messaging 67, log 230, metrics 515, trace 507. Pruebas: 2.687 líneas.

Grafo de dependencias que vigilan las pruebas de arquitectura de Go (`testing/archtest/archtest_test.go:43-91, 130-137`): `application` y `application/authz` sólo importan contratos; `pipeline`, `orchestration`, `outbox`, `hosting`, `authorization`, `approval` sólo contratos; `messaging` además `outbox`; `events` y `messaging/inprocess` sólo contratos; `log`, `trace`, `metrics` sólo biblioteca estándar y el módulo. `log/vanilla` importa `application` y `trace` (`log/vanilla/vanilla.go:15-17`) y `application/pipeline` importa `log`. En Java no hay prueba de arquitectura que vigile nada de esto.

#### `application` (raíz): contratos, con métodos y campos

**`cqrs.go`**

| Símbolo | Líneas | Forma |
|---|---|---|
| `Handler[In,Out]` | 24 | `Handle(ctx, in) (Out, error)` |
| `HandlerFunc` | 29-32 | adaptador |
| `CommandHandler`, `QueryHandler` | 35, 38 | alias de `Handler` |
| `Middleware[In,Out]` | 42 | `func(next Handler) Handler` |
| `Chain(h, middlewares...)` | 45-50 | el primer middleware es el más exterior |

**`context.go`**

- Canales `ChannelWeb/Mobile/Device/API`. `WithChannel` (31-37) recorta, pasa a minúsculas e **ignora** los desconocidos. `Channel` (40).
- `ImportProvenance` (47-51), con JSON: `SourceKey` `sourceKey`, `RunID` `runId`, `SourceFile` `sourceFile,omitempty`. `WithImportProvenance` (54-57) genera `RunID` si es cero. `ImportProvenanceFrom` (62) devuelve `(valor, ok)`.
- `WithActor` (69), `ActorFrom` (76-88): el actor de la petición; si no, el de autorización salvo servicio y sistema; si no, `SystemActor`.
- `WithCorrelationID` (91), `CorrelationID` (96), `WithCausationID` (103), `CausationID` (108). `WithCorrelationID(ctx, "")` **guarda la cadena vacía** y tapa la del padre.

**`ports.go`**

| Símbolo | Líneas | Métodos o campos |
|---|---|---|
| `Validatable` | 14-16 | `Validate() error` |
| `WildcardEventType` | 23 | `"*"` |
| `Publisher` | 26-28 | `Publish(ctx, evt) error` |
| `EventHandler` | 31-33 | `Handle(ctx, evt) error` |
| `Dispatcher` | 43-48 | `Publisher` + `Subscribe(eventType, h) (unsubscribe func())` |
| `EventRecorder` | 52-54 | `Record(ctx, events) error` |
| `EventDecoder` | 57-59 | `Decode(eventType, payload []byte) (Event, error)` |
| `OutboxMessage` | 66-78 | 11 campos sin JSON: `ID`, `EventType`, `AggregateType`, `AggregateID` (cadenas), `AggregateVersion int64`, `Payload []byte`, `OccurredAt time.Time`, `CorrelationID`, `CausationID`, `Attempts int`, `LastError string` |
| `OutboxStore` | 83-89 | `Append(ctx, msgs...)` (se une a la unidad de trabajo); `Pending(ctx, limit, maxAttempts)` (sin procesar, con menos intentos, los más antiguos primero); `MarkProcessed(ctx, id)`; `MarkFailed(ctx, id, cause error)` |
| `IdempotencyStore` | 97-100 | `Get(ctx, key) (value []byte, found bool, err)`; `Put(ctx, key, value, ttl)` |
| `IdempotencyEntry` | 105-114 | 8 campos: `Tenant`, `Subject UUID`, `Key`, `RequestHash`, `ResourceID UUID`, `Status int`, `CreatedAt`, `ExpiresAt` |
| `IdempotencyLedger` | 118-128 | `Find(ctx, tenant, subject, key) (entry, bool, err)` (devuelve también las caducadas); `Reserve(ctx, e)` (`ErrConflict` si otra reservó la clave a la vez); `Remove(ctx, tenant, subject, key)`; `Purge(ctx, before) (int64, err)` (cuántas borró) |
| `IdempotencyKeyed` | 132-134 | `IdempotencyKey() string` |
| `AuditCreated/Updated/Deleted` | 141-145 | `created`, `updated`, `deleted` |
| `AuditRecord` | 149-162 | 12 campos con JSON: `id`, `aggregateType`, `aggregateId`, `aggregateVersion`, `operation`, `actor`, `channel,omitempty`, `import,omitempty` (puntero), `correlationId,omitempty`, `at`, `changes,omitempty`, `events,omitempty` |
| `AuditLog` | 167-171 | `Append(ctx, records...)` (se une a la unidad de trabajo); `Trail(ctx, aggregateType, aggregateID)` (los más antiguos primero) |

**`integration.go`**

| Símbolo | Líneas | Métodos o campos |
|---|---|---|
| `IntegrationEvent` | 24-26 | `IntegrationEventType() string`; el nombre lleva versión, `{context}.{fact}.v{n}` |
| `Envelope` | 29-38 | 8 campos con JSON: `id`, `type`, `source`, `subject`, `OccurredAt` como **`time`**, `correlationId,omitempty`, `causationId,omitempty`, `data` (`json.RawMessage`) |
| `Translator` | 42-44 | `Translate(ctx, evt) ([]IntegrationEvent, error)`; ninguno si el hecho es interno |
| `MessageSender` | 56-58 | `Send(ctx, envelopes...)`; vuelve cuando el transporte los aceptó |
| `MessageHandler` | 61-63 | `HandleMessage(ctx, env) error` |
| `InboxStore` | 77-80 | `Claim(ctx, consumer, messageID) (first bool, err)`; se une a la unidad de trabajo |

**`schema.go`, `module.go`, `dto.go`**

| Símbolo | Líneas | Métodos o campos |
|---|---|---|
| `MigrationPending/Applied/Dirty/Modified/Unknown` | 14-20 | cadenas |
| `ErrSchemaOutdated`, `ErrSchemaDirty` | 23-28 | centinelas que no son de dominio |
| `MigrationStatus` | 31-37 | `context`, `version int64`, `name`, `state`, `appliedAt,omitempty` (puntero a hora) |
| `SchemaMigrator` | 42-51 | `Status(ctx)` (todas: las del código y las de la base); `Migrate(ctx)` (aplica las pendientes en orden y las devuelve; se niega con historial sucio, modificado o desconocido); `Verify(ctx)` (falla con uno de los dos centinelas) |
| `Module` | `module.go:9-12` | `Name()`, `Dependencies() []string` |
| `Starter`, `Stopper` | 15-17, 20-22 | `Start(ctx) error`, `Stop(ctx) error`; opcionales, se detectan por interfaz |
| `Mapper[S,D]`, `MapSlice` | `dto.go:5, 8` | función y su aplicación a una lista |

**`outcome.go`, `ids.go`, `merged.go`, `today.go`**

- `OutcomeOK…OutcomeError`, `Outcome(err)` (`outcome.go:25-45`): `ErrIndeterminate` es `error`; `InvalidIdentity` es `validation`; lo que no es de la taxonomía es `error`.
- `ParseIDs` (`ids.go:16-45`): parte por comas, recorta, salta vacíos; un fallo o la identidad cero añade **un** `ids/format` con el primero; quita duplicados por valor interpretado; más de `MaxPageSize` → `ids/range`; nil si hubo error, lista vacía no nil si no había nada.
- `MergedParties` (`merged.go:16`), `MergedIDs` (22), `WithoutMerged` (50), `WithoutMergedOptional` (60): `f NOT IN (…)`; para opcional, `f IS NULL OR NOT (f IN (…))`; envuelve con `merged parties: %w`.
- `CompanyToday` (`today.go:21`), `DateOf` (26), `TodayOf` (34), `OrToday` (39): con `t` nil, la fecha de UTC; `OrToday` usa `d.IsZero()`.

#### `application/authz`

| Símbolo | Líneas | Métodos, campos y semántica |
|---|---|---|
| `ActorKind` | `authz.go:29-36` | `human`, `service`, `system` |
| `Principal` | 39-45 | `Subject UUID`, `Name`, `PartyID UUID`, `Kind`, `Claims map[string]string` |
| `Principal.Complete()` | 49-54 | sujeto y nombre no vacíos; y servicio o con party |
| `ErrNoCredentials`, `ErrInvalidCredentials` | 59-61 | envuelven `ErrUnauthorized` |
| `Authenticator` | 66-68 | `Authenticate(ctx, credentials) (Principal, error)` |
| `Request` | 71-78 | `Credentials`, `RequestedOrganizations []UUID` (nil si falta), `CorrelationID` |
| `Resolver` | 82-84 | `Resolve(ctx, p, req) Resolution`; nunca un contexto parcial |
| `Outcome` | 95-102 | `allow`, `deny`, `indeterminate` |
| `Reason*` | 105-111 | `incomplete-principal`, `unknown-subject`, `inactive-user`, `locked-user`, `unknown-service-principal` |
| `Resolution` | 114-118 | con JSON: `outcome`, `context,omitempty`, `reason,omitempty`. Invariante `Allow ⇔ Context != nil` |
| `Allowed`, `Denied`, `Undetermined` | 121-134 | `Allowed(nil)` es pánico |
| `Resolution.Err()` | 139-151 | nil si `Allow`; principal incompleto → `ErrUnauthorized`; otra denegación → `ErrForbidden`; resto → `ErrIndeterminate`; mensaje `%w: motivo` |
| `ErrIndeterminate` | 154 | centinela que no es de dominio |
| `WithContext`, `FromContext` | 159-167 | `(contexto, ok)` |
| `(*Context).Actor()` | 170-176 | party, o el sujeto si no hay party |
| `Subject` | 181-187 | `Active`, `Locked`, `Roles []string`, `Permissions`, `Grants` |
| `Directory` | 192-194 | `Subject(ctx, id) (s, found, err)`; error sólo si la fuente no está disponible |
| `AccessLevel` | `context.go:14-33` | `Full`, `ReadOnly`, `Restricted`; `ParseAccessLevel` nunca falla (lo desconocido es `Restricted`); `CanWrite` sólo `Full` |
| `Grant` | 37-41 | `organizationId`, `level`, `includeSubsidiaries` |
| `Context` | 45-58 | 12 campos con JSON: `tenantId`, `subjectId`, `subjectName`, `actorKind`, `actorPartyId,omitzero`, `isGlobalAdmin`, `grants`, `permissions`, `requestedOrganizationIds,omitempty`, `effectiveOrganizationIds`, `policyVersion`, `correlationId,omitempty` |
| `NewContext` | 63-89 | tres invariantes (sujeto y nombre; humano con party; efectivas ⊆ concesiones); calcula las efectivas si son nil; normaliza las tres listas a `[]` |
| `EffectiveOrganizations`, `HasPermission`, `CanRead`, `CanWrite`, `PolicyVersion` | 93-156 | `PolicyVersion`: SHA-256 en hexadecimal de un texto con formato fijo (140-156) |
| `Permission`, `Wildcard`, `PermissionOf`, `WellFormed`, `MustPermission`, `Require`, `RequireWrite` | `permission.go:12-62` | `MustPermission` es pánico si está mal formado |
| `ServicePrincipal` | 74-78 | `Subject`, `Name`, `Permissions` |
| `ServicePrincipalContext` | 83-96 | sin concesiones, nunca administrador global, quita el comodín y los mal formados; `ActorPartyID` = sujeto |
| `ScopeSpec` | `scope.go:18` | sin contexto, `None`; administrador global, `All`; si no, `owner IN efectivas` |

#### `application/authorization`

- `Options` (`resolver.go:16-19`): `TenantID` (por defecto `erp-security`), `ServicePrincipals`.
- `Resolver`, `NewResolver` (31-36).
- **`Resolve` (41-74), en este orden:**
  1. principal incompleto → `Denied("incomplete-principal")` (42-44);
  2. servicio → `service()` (45-47), sin consultar el directorio;
  3. directorio con error → `Undetermined("repository-failure")` (51);
  4. no encontrado → `unknown-subject`; inactivo → `inactive-user`; bloqueado → `locked-user` (52-57). Inactivo se mira antes que bloqueado;
  5. se construye el contexto como humano; **administrador global es quien tiene el permiso comodín** (64), no un rol; `PolicyVersion` de la instantánea (67);
  6. si `NewContext` falla → `Undetermined("invalid-snapshot")` (71); si no, `Allowed`.
- `service()` (76-91): busca por sujeto en la configuración; nombre vacío toma el del principal; fallo → `Undetermined("invalid-service-principal")` (86); no configurado → `unknown-service-principal` (90).
- `MemoryDirectory` (94-98), **`NewMemoryDirectory` (103-105)**, `Put` (108), `FailWith(err)` (115; nil lo restablece), `Subject` (122-130). Con `RWMutex`.
- `Authenticators(all...)` (`authenticators.go:17-43`): gana el primero; `ErrNoCredentials` corta en el acto (30-31); se guarda el primer fallo que no sea credencial inválida y se devuelve ése (32-38); sin autenticadores, `ErrNoCredentials` (39-41); si no, `ErrInvalidCredentials`.

#### `application/pipeline`

- `Validating`: si `Validate()` falla con algo que no es validación, lo convierte en `ValidationError` con campo `""` y código `invalid` (`pipeline.go:30-36`).
- `Transactional`: ejecuta dentro de `uow.Do`.
- `RetryOnConflict(attempts, backoff)`: `attempts < 1` es 1; espera `backoff*i` cancelable (73-83).
- `Logging`: una línea por ejecución, `Warn` si falla, `Info` si no; correlación explícita.
- **`FieldRequest` = `request`, `FieldOutcome` = `outcome`** (`observed.go:15-18`): atributos de span y campos de log.
- `Observed(logger, tracer, meter)` (30-72): span con el nombre del tipo de la petición (del valor cero de `In`, 34-35); histograma `karpo.usecase.duration` con etiquetas `request` y `outcome` (45); atributos del span (46); `RecordError` sólo si el desenlace es `error` (47-49); log sólo si falla y hay logger, con `request`, `outcome`, `duration_ms`, `error`, `correlation_id` si existe y la traza (52-67): `Error` «use case failed» para lo inesperado, `Debug` «use case rejected» para lo que explica la taxonomía.
- `RequirePermission`: valida el código al componer y llama a `authz.Require`.
- `Idempotent(store, ttl)` y `CodeIdempotencyKeyReused` (`idempotency.go:40-89`): sin clave o clave vacía, pasa (43-46); clave `%T:%q:%s` (47); huella SHA-256 del JSON de la petición (50-55); guarda `{"request","result"}`; huella distinta → violación de regla (64-67); decodifica el resultado en `Out` (68); el resultado se guarda después de `next` (ventana documentada, 36-39).

#### `application/outbox`

- `Recorder` (23), `NewRecorder` (28), `Record` (31): serializa cada evento; id y hora de respaldo si faltan; correlación y causalidad del contexto.
- `Relay` (64), `RelayOption` (77), `WithBatchSize` (80; 100), `WithMaxAttempts` (83; 10), `WithRelayLogger` (88), `WithRelayName` (92; `outbox`), `WithRelayTelemetry` (99), `DeliverFunc` (104), `NewRelay` (107), `NewForwarder` (120), `RelayOnce` (229), `Recorders` (256), `Run` (272).
- `deliver` (208) abre un span `KindProducer` con `WithNewRoot` (209).
- `RelayOnce`: un fallo de entrega se registra (`Warn`) y se marca; **no** es error de la vuelta. Sólo los fallos del almacén al marcar se devuelven juntos (229-252).
- `Run` (272-291): repite mientras salgan lotes completos; registra el error si el contexto sigue vivo; **sólo sale con `ctx.Err()`** (285-287). No lo llama nadie en la referencia ni tiene prueba.
- `pendingAges` es estado global del proceso (142-178). `oldestPendingAge` usa un contexto con plazo de 2 s y el reloj del dominio (194-205).

#### `application/orchestration`

`ErrEventsNotPublished`, `Orchestrator[ID,T]`, `Option`, `WithAuditLog`, `WithOutbox`, `WithPublisher`, `New`, `Repository()`, `Create`, `Update`, `Delete`, `Execute` (función sólo porque los métodos de Go no admiten parámetros de tipo, `orchestrator.go:127-129`).

- `commit` sella la auditoría, guarda o borra, registra eventos y auditoría; envuelve con `recording events: %w` y `recording audit: %w`.
- **`auditRecord` (194-222):** id nuevo; tipo, id y versión del agregado; operación; actor; **canal** y **correlación** del contexto (204-205); hora; la importación sólo si el contexto la lleva (208-210); la instantánea posterior no se toma al borrar (212-214); `Changes` por `Diff(before, after)` **sólo si hay alguna instantánea** (215-217), es decir, sólo si el agregado es `Snapshotter`; `Events` con los tipos de evento en orden (218-220).
- `afterCommit` (224-239): limpia los eventos del agregado siempre; sin publicador o sin eventos, nada; publica todos aunque alguno falle; si falló alguno, `ErrEventsNotPublished` con todos.

#### `application/messaging`

`ValidType` (`messaging.go:29`), `TypeOf` (32), `Recorder` (47), `NewRecorder` (58), `Use` (63), `On` (75), `Record` (90), `Envelope(source, m)` (139), `NewRelay` (148), `Consumer` (162), `NewConsumer` (174), `Name` (179), `Handle` (184), `Types` (198), `HandleMessage` (210), `Lag` (261), `WithTelemetry` (`telemetry.go:32`), `OutcomeDuplicate`, `OutcomeIgnored` (13-16).

`HandleMessage` (210-250): sin manejador se confirma sin efecto (cuenta `ignored` bajo el tipo `other`); sobre sin id → validación, pero se cuenta; reclamación del inbox y manejador en la misma unidad de trabajo; span `KindConsumer` (`telemetry.go:59`); ante un pánico cierra el span, cuenta el fallo y lo relanza. Histograma `karpo.messaging.lag` con once cubos propios (38-39).

#### `application/hosting` y `application/approval`

- `Host` (`host.go:14`), `NewHost` (21; duplicado, dependencia desconocida, ciclo; orden determinista por nombre), `Modules` (79; copia), `Start` (82; si falla, para los ya arrancados), `Stop` (96; orden inverso). `started` no está protegido.
- `Policy` (`approval.go:25-27`): `Requires(ctx, company, action) (bool, error)`. `Never` (30-33), `Fixed` (36-41; mapa de acciones).
- `ApprovePermission` (46-49): `purchases.supplier.block` → `Purchases.Supplier.ApproveBlock`.
- `Repository` (62; alias), `Service{Repo}` (67-69).
- `RequestInput` (72-81): `Company`, `Action`, `Target`, `Payload json.RawMessage`, `Reason`, `Group` (vacío: la propia acción).
- `PendingKeyField`, `Request` (98), `Approve`, `Reject`, `Cancel`. `Request` hace comprobar y luego guardar (107-116): Go cierra la carrera con el índice único de SQL.

#### `domain/approval`

- `AggregateType` (19), `RequestID` (22), `NewRequestID` (25), `Status` y `Final()` (28-39), `Action` (45), `ParseAction` (48), `Segments()` (74).
- `Target` (83-86): `type`, `id`.
- Cuatro `Code*` (89-94): `approval.already_resolved`, `approval.self_resolution`, `approval.comment_required`, `approval.not_requester`.
- `Request` (99-102), `State` (105-121) con doce campos: `Company`, `Action`, `Target`, `Payload`, `Reason`, `RequestedBy`, `RequestedAt`, `Status`, `ResolvedBy`, `ResolvedAt`, `Comment`, `Group`.
- `GroupBlock` (125), `ErrPending` (130), `Option` (133), `InGroup` (136), `PendingKeyFor` (139), `PendingKey()` (144), `Group()` (152).
- `New` (160; siete comprobaciones acumuladas en una `Validation`, 165-177), `Reconstitute` (192; sin validar), `State()`, `Status()`, `Action()`, `Company()`, `RequestedBy()` (201-217), `Approve` (231), `Reject` (243), `Cancel` (260).
- Eventos (`events.go`): `Requested` (19-27: `company`, `action`, `target`, `payload,omitempty`, `reason,omitempty`, `requestedBy`), `Resolution` (34-42: `company`, `action`, `target`, `payload,omitempty`, `requestedBy`, `resolvedBy`, `comment,omitempty`), `Approved` (45-48), `Rejected` (54), `Cancelled` (63). **Los tres de resolución incrustan `Resolution` además de `EventMeta`**: en JSON salen las dos aplanadas.

#### `events`, `events/inprocess`, `messaging/inprocess`

- `events/event.go`: `Event` (21), `Wildcard`, `TypeOf` (28), `Subscribe` (39), `Registry` (50), `NewRegistry` (56), `Register` (61), `Decode` (75; tipo desconocido → `ErrUnsupported`), `Encode` (86).
- `Bus` (`bus.go:20`): `New` (27), `Subscribe` (32), `Publish` (53). Copia los suscriptores bajo cerrojo de lectura (primero los del tipo, después los del comodín), los llama sin cerrojo, y antes de cada uno mira `ctx.Err()`: si el contexto terminó, devuelve ese error y **descarta los fallos ya acumulados** (63-72).
- `Broker` (`broker.go:21`): `NewBroker` (35), `Subscribe(consumer, h, types...)` (39), `Send` (51). La baja quita **todas** las suscripciones de ese nombre de consumidor (46). `Send` no mira el contexto. **No tiene fichero de pruebas propio.**

#### `time`, `cache`

- `time.Clock` (`clock.go:10-19`): `Now()`, `Since(t)`, `Sleep(d)`.
- `fake.FakeClock` (`fake.go:12-53`): `New`, `Now`, `Since`, `Sleep` (avanza), `Advance`, `Set`; con `RWMutex`. `real.RealClock`, `real.New` (`real.go:11-29`).
- `cache.Cache[K,V]` (`cache.go:10`): `Get`, `Set` (con `ttl <= 0`, sin caducidad), `Delete`, `Clear`. `memory.MemoryCache`, `New` (28), `NewWithClock` (33). `Get` lee, suelta el cerrojo y, si caducó, borra **la clave** sin mirar qué hay (`memory.go:42-57`).

#### `log` y `log/vanilla`

**Contrato (`log/logger.go`):** `Level` (9-16: `LevelDebug` -4, `LevelInfo` 0, `LevelWarn` 4, `LevelError` 8; son los números de `slog`). `Logger` (20-27): `Debug`, `Info`, `Warn`, `Error` (`msg`, `args...`), `With(args...) Logger`, `WithContext(ctx) Logger`.

**`log/default.go`:** `Default()` (12) escribe en `slog.Default()` en cada llamada (22-28), con los argumentos de `With` delante y pasando el contexto. `Discard()` (15).

**`log/vanilla/vanilla.go`: está hecho entero sobre `log/slog`.**

| Símbolo | Líneas | Qué es |
|---|---|---|
| `CorrelationIDKey`, `CausationIDKey`, `ActorKey` | 21-25 | `correlation_id`, `causation_id`, `actor` |
| `VanillaLogger` | 28-31 | un `*slog.Logger` y un contexto |
| `NewJSON(w, minLevel)` | 34-39 | `slog.NewJSONHandler` con nivel mínimo |
| `NewText(w, minLevel)` | 42-47 | `slog.NewTextHandler` |
| `New(slog.Handler)` | 50-55 | **tipo de slog en la firma** |
| `Default()` | 58-60 | texto en la salida estándar, nivel Info |
| `ForService(service, version, env)` | 65-74 | JSON en la salida estándar, nivel Info, con `service` y, si no están vacíos, `version` y `env` |
| `Slog()` | 78 | **devuelve `*slog.Logger`**; sirve para `slog.SetDefault`, de modo que `log.Default` escriba en el mismo destino |
| `With` | 96-101 | atributos fijos; conserva el contexto |
| `WithContext` | 103-111 | nil vale como contexto vacío |
| `contextHandler.Handle` | 119-147 | añade correlación y causalidad si no están vacías, traza si el span es válido y **sólo el id** del actor si no es el sistema; quita lo que ya venga como atributo **de la llamada** con la misma clave (134-142) |

Hecho que no estaba dicho: «un atributo explícito gana» sólo vale para los atributos de la llamada. Los fijados con `With` van al manejador por `WithAttrs` (149-151) y no se comparan: una clave repetida entre `With` y el contexto saldría dos veces. Ninguna prueba lo ejercita.

**Qué es observable** (lo que comparan las pruebas):

- JSON: una línea por registro, un objeto con las claves `msg` y `level`, y cada atributo como clave de primer nivel (`log/vanilla/vanilla_test.go:23-31`).
- Niveles como texto en mayúsculas: `INFO` (`vanilla_test.go:29`), `WARN` (`:49`), `ERROR` (`application/pipeline/observed_test.go:89`).
- Texto: pares `clave=valor` (`log/vanilla/context_test.go:100`: `correlation_id=corr-2`; `application/outbox/relay_log_test.go:51`: `message_id=m-1`, `event_type=widget.renamed`, `attempt=1`, y el texto `broker unreachable`).
- El nivel mínimo filtra: con nivel Info no sale nada de `Debug` (`observed_test.go:80-82`).
- El nombre del actor no se escribe nunca.

La clave `time` y el formato exacto de la hora son de `slog`; ninguna prueba del alcance los compara.

#### `metrics` y `metrics/vanilla`

**Contrato (`metrics/metrics.go`):**

| Símbolo | Líneas | Forma |
|---|---|---|
| `UnitSeconds`, `UnitNone` | 17-20 | `s`, `""` |
| Ocho nombres de métrica | 23-32 | `http.server.request.duration`, `karpo.usecase.duration`, `db.client.operation.duration`, `db.client.connections`, `karpo.outbox.relayed`, `karpo.outbox.oldest_pending_age`, `karpo.messaging.handled`, `karpo.messaging.lag` |
| Once claves de etiqueta | 35-47 | `method`, `route`, `status`, `request`, `outcome`, `engine`, `operation`, `state`, `event_type`, `consumer`, `outbox` |
| `Meter` | 50-61 | `Counter(name, unit, help)`; `Histogram(name, unit, help, buckets...)`; `Gauge(name, unit, help, read func() float64, labels...) (unregister func())`. Pedir dos veces el mismo nombre da el mismo instrumento |
| `Counter` | 64-66 | `Add(ctx, n, labels...)` |
| `Histogram` | 69-71 | `Record(ctx, v, labels...)` |
| `Noop`, `OrNoop` | 74-82 | — |

**`metrics/vanilla/vanilla.go`:**

- `DefaultBuckets` (25): 0.001, 0.0025, 0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5, 10.
- `Registry`, `NewRegistry` (37-45). `family()` (66-85): reusar un nombre con otro tipo de instrumento es pánico (71); los cubos se copian y **se ordenan** (80-81); los cubos de una segunda petición del mismo nombre se ignoran.
- `Gauge` (99-114): sustituye al lector de la misma serie; la baja sólo quita la serie si sigue siendo suya (comparación de identidad, 110).
- Etiquetas: un número impar se **trunca** al par anterior (118, 169); la serie se identifica por los pares en el orden dado.
- `Add` (133-140): ignora negativos y NaN. Acepta `+Inf`.
- `Record` (144-155): ignora NaN (145); el valor cae en el cubo del **primer límite >= v** (151), así que un valor igual al límite entra en ese cubo y uno mayor que todos va a `+Inf`; suma y cuenta siempre. Acepta negativos e infinitos.
- Lecturas para pruebas: `CounterValue` (174), `HistogramCount` (189), `HistogramTotal` (203), `GaugeValue` (218; `(valor, ok)`; lee fuera del cerrojo), `SeriesLabels` (237; ordenadas).
- `Handler()` (254-259): `Content-Type: text/plain; version=0.0.4; charset=utf-8`.
- `WriteText` (267-340): familias por nombre; contador con sufijo `_total`; histograma con `_bucket{le=…}` acumulado, `le="+Inf"`, `_sum`, `_count`; los indicadores se leen **fuera** del cerrojo (285-290, 324-328); una familia sin series no se escribe (329-331); `# HELP` sólo si hay ayuda, con `\` y salto de línea escapados (333).
- `promName` (353-362): saneado más `_seconds` para la unidad `s` y `_bytes` para `By`.
- `sanitize` (364-373): byte a byte; valen `_`, `:`, letras ASCII y dígitos salvo en la primera posición; lo demás es `_`.
- `promLabels` (375-393): en el nombre de etiqueta, además, `:` pasa a `_`; en el valor se escapan `\`, `"` y salto de línea.
- `promFloat` (395-405): `+Inf`, `-Inf`, `NaN`; el resto con `strconv.FormatFloat(v, 'g', -1, 64)`.
- `RegisterRuntime` (408-424): `go.goroutines`, `go.memory.heap` (unidad `By`), `go.gc.cycles`.

#### `trace` y `trace/vanilla`

**Contrato (`trace/trace.go`):**

| Símbolo | Líneas | Forma |
|---|---|---|
| `TraceParentHeader` | 18 | `traceparent` |
| `TraceIDKey`, `SpanIDKey` | 21-24 | `trace_id`, `span_id` |
| `SpanContext` | 27-31 | `TraceID [16]byte`, `SpanID [8]byte`, `Sampled bool` |
| `IsValid`, `TraceIDString`, `SpanIDString`, `TraceParent` | 34-54 | todo ceros no es válido; hexadecimal en minúscula; `TraceParent` da `""` si no es válido |
| `ParseTraceParent` | 56-87 | `(SpanContext, ok)`; acepta versiones desconocidas; rechaza `ff`, mayúsculas e ids todo ceros |
| `Kind` | 101 | entero |
| **`KindInternal`, `KindServer`, `KindClient`, `KindProducer`, `KindConsumer`** | 103-109 | 0 a 4 |
| `Kind.String()` | 111-124 | `internal`, `server`, `client`, `producer`, `consumer`; lo desconocido es `internal` |
| `StartConfig` | 127-131 | `Kind`, `RemoteParent SpanContext`, `NewRoot bool` |
| `StartOption`, `WithKind`, `WithRemoteParent`, `WithNewRoot`, `NewStartConfig` | 134-155 | opciones funcionales |
| `Tracer` | 158-162 | `Start(ctx, name, opts...) (ctx, Span)` |
| `Span` | 165-177 | `Context() SpanContext` (el valor cero en el no-op); `SetName(name)`; `SetAttributes(kv...)`; `RecordError(err)` (nil se ignora); `End()` (las llamadas siguientes no hacen nada) |
| `ContextWithSpan`, `FromContext`, `LogAttrs` | 182-202 | `FromContext` nunca devuelve nil; `LogAttrs` da nil sin span válido |
| `Noop`, `OrNoop` | 205-213 | el no-op deja el contexto intacto |

**`trace/vanilla/vanilla.go`:**

- `FinishedSpan` (19-27): `Name`, `Kind`, `Context`, `ParentID [8]byte` (cero en la raíz), `Start`, `End`, `Attributes []any` (pares, en orden), `Err error`. `Duration()` (30), `HasParent()` (33), `Attr(key)` (36-44; el último valor puesto, o nil).
- `Exporter` (48-50): `Export(span)`; debe admitir uso concurrente y no bloquear.
- `Tracer` (53-57), `Option` (62), `WithExporter` (65-71; nil se ignora), `WithSampleRatio` (77-79; **recorta a [0, 1]**), `WithClock` (82), `New` (86-92; proporción 1).
- **`Start` (95-116):** manda `WithNewRoot`; si no, el padre remoto si es válido (99-100); si no, el span del contexto (102). Con padre válido, el hijo hereda la traza y **`Sampled`**, y apunta al padre (106-109). Sin padre, id de traza nuevo y decisión de muestreo (111-112). El id de span es siempre nuevo (114).
- `sample` (120-128): determinista a partir de los 8 últimos bytes del id de traza. `randomID` (131-140): `crypto/rand`, nunca todo ceros.
- Span: `SetName` no hace nada tras `End` (158-164). `SetAttributes` **no guarda nada si el span no está muestreado** (167) ni tras `End`, y descarta el último argumento si son impares (173). `RecordError` ignora nil y no hace nada tras `End` (177-186). **`End` sólo cuenta una vez** (190); un span no muestreado conserva sus ids pero **no se exporta** (198); exporta fuera del cerrojo (197-203).
- `Recorder` (207-255): `NewRecorder(limit)` con `limit <= 0` vale 1024 (215-220); al llenarse descarta el más antiguo (226-228); `Spans()` copia en orden de fin; `Named`; `Reset`.
- `LogExporter` (260-280): una línea `Debug` «span» con `span`, `kind`, `trace_id`, `span_id`, `duration_ms`, `parent_span_id` si hay padre, `error` si lo hay, y los atributos.

### 1.4 Inventario de pruebas de Go (94)

«Dobles» = importa `persistence/memory`, `testing/testkit`, `testing/repotest` o `application/internal/apptest`, fuera del alcance.

| Fichero | N.º | Pruebas | Dobles | Lo que condiciona el porte |
|---|---|---|---|---|
| `application/context_test.go` | 1 | `TestActorFrom_FallsBackToAuthorization` | No | Construye `authz.Context` por literal, sin tipo de actor ni party (`:21`) |
| `application/ids_test.go` | 8 | `TestParseIDs_SplitsTrimsAndSkipsEmpty`, `_DeduplicatesAfterParsingKeepingFirstOrder`, `_EmptyIsAnEmptyNonNilList`, `_MalformedGivesOneFormatError`, `_ZeroIdentityIsAFormatError`, `_ExactlyTheMaximumPasses`, `_OneOverTheMaximumIsARangeError`, `_DuplicatesDoNotCountTowardsTheMaximum` | No | Distingue nil de lista vacía (`:51`); compara mensajes enteros (`:62`, `:97`) |
| `application/approval/approval_test.go` | 10 | `TestApprovePermission`, `TestPolicies`, `TestRequest_RecordsRequester`, `TestApprove_NeedsPermission`, `TestApprove_NotByRequesterEvenWithPermission`, `TestReject_NeedsComment`, `TestResolveTwice`, `TestCancel_ByRequesterWithoutPermission`, `TestNoAuthorizationContext`, `TestRequest_OnePendingPerGroupAndTarget` | Sí | Repositorio con `Exists` por especificación y versión (`:79`) |
| `application/authorization/resolver_test.go` | 2 | `TestResolver`, `TestAuthenticators_FirstThatRecognizesTheCredentialsWins` | No | Serializa `authz.Context`: `null` sin contexto y `[]` para las tres listas (`:66-72`) |
| `application/authz/authz_test.go` | 9 | `TestPermissionCodes`, `TestNewContext_Invariants`, `TestHasPermission`, `TestAccessLevels_P2`, `TestRequire`, `TestResolutionErrors`, `TestServicePrincipalContext_DropsWildcard`, `TestPolicyVersion_IsDeterministic`, `TestScopeSpec` | No | Usa permisos mal formados como valores (`:37`, `:80`, `:141`); pánico de `MustPermission` |
| `application/hosting/host_test.go` | 1 | `TestHost_OrdersModulesByDependencies` | No | Cuatro escenarios en una prueba |
| `application/messaging/messaging_test.go` | 4 | `TestValidType`, `TestRecorder_TranslatesInTheUnitOfWork`, `TestConsumer_InboxMakesRedeliveryHarmless`, `TestRelay_ThroughTheInProcessBroker` | Sí (3 de 4) | Compara los bytes del JSON (`:78`); `errors.Is(err, boom)` a través del prefijo (`:87`); campo desconocido ignorado (`:121`) |
| `application/messaging/panic_test.go` | 1 | `TestConsumer_PanicsAndEnvelopesWithoutIdAreCounted` | Sí | El pánico debe seguir propagándose con su valor |
| `application/orchestration/audit_test.go` | 2 | `TestOrchestrator_AuditTrail`, `TestOrchestrator_AuditRolledBackWithTheCommand` | Sí | Agregado propio con `Activation`, `Audited`, `Money`; `errors.Is(err, boom)` (`:133`) |
| `application/orchestration/orchestration_test.go` | 5 | `TestOrchestrator_RecordsEventsInTheSameUnitOfWork`, `_FailedBehaviourPersistsNothing`, `_ExecuteReturnsTypedResult`, `_DeleteAndNotFound`, `_PublishesAfterCommit` | Sí | `Widget` y el arnés |
| `application/outbox/outbox_test.go` | 1 | `TestOutboxRelay_DeliversDecodedEventsAtLeastOnce` | Sí | Observa `Attempts` y `LastError` |
| `application/outbox/pending_age_test.go` | 1 | `TestRelay_PendingAgeOfRelaysSharingAName` | Sí | Estado global `pendingAges` |
| `application/outbox/relay_log_test.go` | 2 | `TestRelay_IsNotSilentByDefault`, `TestRelay_CanBeSilencedOnPurpose` | Sí | Sustituye el logger del proceso (`:36`); busca `clave=valor` en texto |
| `application/pipeline/logging_test.go` | 2 | `TestLogging_CarriesTheCorrelationWithAnyLogger`, `TestDefault_PassesTheContextToSlog` | No | `slog.SetDefault` (`:36`, `:56`) |
| `application/pipeline/observed_test.go` | 4 | `TestObserved_OutcomeFollowsTheTaxonomy` (10 casos), `_SpanIsAChildOfTheCallerSpan`, `_WithoutDestinationsDoesNothing`, `TestLogging_TakesTheCorrelationFromTheContext` | No | Etiqueta con el nombre del tipo (`:29`); nivel `ERROR` (`:89`); tres destinos nil |
| `application/pipeline/pipeline_test.go` | 3 | `TestMiddleware_ChainOrderValidationTransactionAndIdempotency`, `TestRetryOnConflict`, `TestIdempotent_KeyBelongsToTheCallerAndToTheRequest` | Sí (2 de 3) | Contexto de autorización por literal (`:114`) |
| `domain/approval/approval_test.go` | 8 | `TestNew_RaisesRequested`, `TestNew_Validates`, `TestApprove_RaisesApprovedWithPayload`, `TestRequesterCannotResolve`, `TestRejectNeedsComment`, `TestCancel_OnlyRequester`, `TestResolvedOnlyOnce`, `TestPendingKey` | No | Carga `{` no válida (`:55`) |
| `events/inprocess/bus_test.go` | 4 | `TestBus_TypedSubscribeAndUnsubscribe`, `TestBus_WildcardAndJoinedErrors`, `TestBus_ContextCancelled`, `TestRegistry_RoundTrip` | No | `context.WithCancel` (`:70`); ida y vuelta JSON de un evento |
| `time/fake/fake_test.go` | 1 | `TestFakeClock` | No | — |
| `cache/memory/memory_test.go` | 3 | `TestMemoryCache_BasicOperations`, `_TTL_WithFakeClock`, `_Concurrent` | No | 50 goroutines |
| `log/vanilla/context_test.go` | 4 | `TestVanillaLogger_ReadsTheContext`, `_WithoutContextAddsNothing`, `_ExplicitAttributeWins`, `_TextAlsoReadsTheContext` | No | El nombre del actor no se escribe nunca |
| `log/vanilla/vanilla_test.go` | 2 | `TestVanillaLogger_JSON`, `TestVanillaLogger_With` | No | Claves `msg`, `level` |
| `metrics/vanilla/vanilla_test.go` | 7 | `TestRegistry_ExposesACounterAndAHistogram`, `_SameNameSameInstrument`, `_EscapesLabelValues`, `_ConcurrentUse`, `TestRegisterRuntime`, `TestNoop`, `TestRegistry_ConcurrentRecordingAndExport` | No | Raspa por HTTP; compara líneas exactas (`30.15`, `12.5`, `le="0.1"`); dos pruebas con goroutines |
| `trace/trace_test.go` | 4 | `TestParseTraceParent` (15 casos), `TestTraceParent_RoundTrip`, `TestNoop_LeavesContextUntouched`, `TestStartConfig` | No | — |
| `trace/vanilla/vanilla_test.go` | 5 | `TestTracer_ParentAndChildShareTheTrace`, `_ContinuesARemoteParent`, `_Sampling`, `TestRecorder_KeepsTheLastSpans`, `TestLogExporter_WritesSpansAtDebug` | No | Muestreo estadístico (entre 800 y 1.200 de 2.000) |

Tres hechos sobre este inventario:

1. **Dependen de dobles 29 pruebas**, en nueve ficheros.
2. **Sólo tres pruebas de Go usan goroutines:** `TestMemoryCache_Concurrent`, `TestRegistry_ConcurrentUse` y `TestRegistry_ConcurrentRecordingAndExport`. El bus, el broker, el outbox y la idempotencia no tienen ninguna: las pruebas con hilos que pide Javier son todas nuevas.
3. **Código que ninguna prueba ejercita** (búsqueda en `pkg`, `integration` y `examples`): `MergedIDs`, `WithoutMerged`, `WithoutMergedOptional`, `DateOf`, `TodayOf`, `OrToday`, `MapSlice`, `Relay.Run`, `messaging.Lag`, `WithBatchSize`, `WithMaxAttempts`, `ForService`, `real.New`, `vanilla.Default`, `IdempotencyLedger`, y de `schema.go`: `ErrSchemaDirty`, `MigrationStatus`, las constantes de estado y `SchemaMigrator` por su nombre. **Corrección:** `ErrSchemaOutdated` sí se comprueba, en `examples/parties/parties_test.go:234` y en `integration/integration_test.go:247`, pero sobre el migrador de persistencia, que está fuera del alcance. `outbox.Recorders` sólo se prueba en `examples/`. Además, varios paquetes se prueban desde otro: el `Broker` desde `application/messaging`, `events.Registry` desde `events/inprocess`, `log.Default` desde `pipeline` y `outbox`, `metrics.Noop` desde `metrics/vanilla`, `Chain` y `Outcome` desde `pipeline`. Consecuencia para Java, que se mantiene: JaCoCo exige 80 % por paquete y PIT se lanza con `-DtargetTests=<paquete>.*` (`docs/FORMA-DE-TRABAJO.md` §8), así que esos paquetes necesitan pruebas propias que Go no tiene.

### 1.5 Lo que observan las pruebas en los paquetes de apoyo (para los dobles)

Leído en `persistence/memory/store.go`, `outbox.go`, `inbox.go`, `memory_repo.go:73-162`, `testing/testkit/fixtures.go`, `testing/repotest/widget.go:48-68, 135-147` y `application/internal/apptest/apptest.go`:

- `Store.Do`: unidades de trabajo en serie (un `Mutex`); la anidada se une a la exterior; al fallar o entrar en pánico deshace en orden inverso (`store.go:53-99`).
- Repositorio: `Get` copia y marca la versión; `Save` con tres conflictos (`identity already exists`, `aggregate no longer exists`, `stale version`); `Delete` con `NotFound` y `stale version`.
- `Outbox`: `Pending` ordena por `OccurredAt` y luego id, con límite y filtro de intentos; `MarkFailed` suma intento y guarda el texto; `Append` se deshace.
- `Inbox.Claim` se deshace; `IdempotencyStore` con caducidad y reloj inyectable (`outbox.go:110-173`).
- `Harness`: reloj falso instalado como reloj del dominio, bus, almacén, outbox, registro.

---

## 2. Fuentes y patrones

| Fuente | Qué aporta aquí | ¿Encaja? |
|---|---|---|
| **JLS §14.20.3** y Javadoc de `Throwable.addSuppressed` | El lenguaje ya resuelve «varios fallos a la vez»: manda el primero y los demás van como suprimidos | Sí: sustituye a `errors.Join` sin inventar una excepción compuesta |
| **Goetz, *Java Concurrency in Practice*** §4.5, §5.2.3, §7.1, §10.1.4, cap. 12 | Documentar la política de sincronización; listas de oyentes; cancelación e interrupción; llamadas abiertas; pruebas con barreras y cerrojos de cuenta | Sí. Límite: una prueba no demuestra que no haya carreras; Go tiene `-race` y Java no tiene equivalente sin jcstress, que no está aprobado |
| **Bloch, *Effective Java* (3.ª ed.)** ítems 2, 50, 73, 79, 82 | Constructor por pasos para las opciones funcionales; copias defensivas para los `[]byte`; excepciones propias de la abstracción; documentar la seguridad entre hilos | Sí |
| **Documentación del JDK 25:** `ConcurrentHashMap`, `CopyOnWriteArrayList`, `System.nanoTime`, `System.Logger` (JEP 264), `com.sun.net.httpserver`, `java.lang.management`, `SecureRandom`, `HexFormat`, `MessageDigest` | Todo lo que Go saca de su biblioteca estándar tiene pieza del JDK | Sí, con una excepción: **el JDK no tiene equivalente de `slog.Handler`** ni manejadores JSON o de texto `clave=valor`. `System.Logger` no lleva atributos estructurados ni se puede redirigir en ejecución |
| **Documentación de `log/slog` de Go** (`Handler`, `JSONHandler`, `TextHandler`, `HandlerOptions.Level`, `Record`) | Define el formato que hoy escribe `log/vanilla`: claves `time`, `level`, `msg` seguidas de los atributos; niveles `DEBUG`, `INFO`, `WARN`, `ERROR`; texto `clave=valor` con comillas cuando el valor las necesita | Sí, como especificación del formato a reproducir. Es la fuente que faltaba, al mismo título que W3C Trace Context y Prometheus |
| **Paquete `context` de Go** | Cancelar un padre termina a los hijos y no al revés; la cancelación es cooperativa | Sí, en la forma mínima que usa el alcance |
| **`encoding/json` de Go:** `omitempty`, `omitzero`, aplanado de structs incrustados, claves de mapa ordenadas | Define qué es «el mismo documento JSON» | Sí, como equivalencia por árbol, no byte a byte |
| **RFC 8259**, **RFC 3339** | Gramática del validador de la carga de `approval`; forma de los instantes | Sí |
| **W3C Trace Context** | `ParseTraceParent` la implementa (`trace/trace.go:56-87`) | Sí |
| **Formato de exposición de texto de Prometheus 0.0.4** | `WriteText` | Sí. Punto delicado: el formato `'g'` de Go, que `Double.toString` no reproduce |
| **Hohpe y Woolf, *Enterprise Integration Patterns***; **Richardson, *Microservices Patterns***; **Evans, *Domain-Driven Design***; **CloudEvents 1.0** | Los patrones que nombra la propia referencia (`integration.go:15-19`, `:28`) | Sí: el patrón ya está elegido |
| **Gamma y otros, *Design Patterns*:** Decorator | `Middleware` y `Chain` | Sí |
| **Jackson** (documentación de la versión que se fije) | Códec JSON aprobado | Sí. Todo lo dicho sobre la versión está sin confirmar (§4) |
| Micrometer, SLF4J, Logback, OpenTelemetry Java, Guava `EventBus`, jcstress, Awaitility, JMH | Soluciones reconocidas | **No:** son dependencias fuera de la lista de `CLAUDE.md`, y la regla 9 de `archtest` deja OpenTelemetry fuera del framework |

---

## 3. Convenciones que la tarea obliga a fijar

### 3.1 Las ocho resueltas con el asesor

Todo este apartado es **recomendación del asesor**, salvo donde digo «hecho». Las referencias de Go las he comprobado yo.

1. **Cancelación y plazo en `Context`: entran, en forma mínima.** Hecho: los usan `pipeline.go:78-82`, `bus.go:65`, `outbox.go:195` y `outbox.go:285-287`. Forma: `withCancel()` y `withTimeout(Duration)` devuelven un `Cancelable` (`AutoCloseable`); lectura con `isDone()`, `throwIfDone()`, `remaining()`; espera con `awaitDone(Duration)`. Plazo con `System.nanoTime()`, sin hilo temporizador. Cancelar no interrumpe hilos. Dos excepciones nuevas (`CanceledException`, `DeadlineExceededException`) que no son `DomainException`.
2. **Nombre del tipo de evento:** nombre explícito más `Class<E>` en cada registro, y una constante `TYPE` por evento. `events.TypeOf` y `messaging.TypeOf` desaparecen. `Registry.decode` comprueba además que el evento declara el nombre pedido.
3. **JSON:** el mismo documento que Go comparado como árbol. Dentro: `UUID`, `UuidIdentifier`/`LongIdentifier`, `Instant`, `EventMeta` aplanada, JSON crudo, los tipos de `approval`, `Envelope` y el contexto de autorización. Fuera, en `BACKLOG.md`: `Money`, `Date`, `ValidPeriod`, `AuditRecord`, `MigrationStatus`. Ficheros dorados generados con Go 1.27.0.
4. **JSON en el dominio:** validador propio de sintaxis en `internal`, fijado con una tabla generada con `json.Valid`; carga como tipo valor mínimo sólo con JDK.
5. **Dobles de prueba:** mínimos, sólo en `src/test`, seguros entre hilos. No se aplaza ninguna prueba.
6. **Pruebas con varios hilos:** no se cambia el contrato de Go; se escribe el contrato de concurrencia en el Javadoc y en una tabla nueva de `docs/correspondencias.md`. Única excepción: la ventana de `MemoryCache.Get` se cierra con borrado condicional. `Host` se documenta como confinado al hilo de arranque.
7. **Varios fallos y centinelas que no son de dominio:** el primero manda y los demás van suprimidos; un prefijo de contexto no cambia el tipo (lo exigen `messaging_test.go:87` y `audit_test.go:133`); excepción propia sólo en Broker, Host y `ErrEventsNotPublished`. Una clase por centinela no de dominio: `IndeterminateException`, `EventsNotPublishedException`, `SchemaOutdatedException`, `SchemaDirtyException`.
8. **Biblioteca estándar de Go:** logger del proceso propio y sustituible (`Log.setDefault` devuelve con qué restaurar), con `System.Logger` como destino inicial; `Registry.handler()` como `HttpHandler` del JDK; indicadores `jvm.threads`, `jvm.memory.heap`, `jvm.gc.cycles`. Esto resuelve `log.Default`, no `log/vanilla` (punto 12 de §3.3).

### 3.2 Contratos de concurrencia de la referencia (hechos)

| Pieza | Qué protege Go | Qué garantiza y qué no |
|---|---|---|
| `Bus` | `RWMutex` sobre el mapa y el contador (`bus.go:20-24`) | Publicar trabaja sobre una copia; los manejadores corren en el hilo que publica, sin cerrojo. Una baja simultánea puede recibir aún un evento |
| `Broker` | `RWMutex` sobre la lista (`broker.go:22`) | Lo mismo |
| `MemoryCache` | `RWMutex` (`memory.go:22`) | Ventana entre leer y borrar el caducado: un `Set` intermedio se pierde |
| `Relay` | Nada propio; `pendingAges` con dos niveles de cerrojo | «Al menos una vez»; dos relays sobre el mismo almacén pueden entregar dos veces |
| `Idempotent` | Nada | Dos primeras peticiones simultáneas con la misma clave se ejecutan las dos (documentado) |
| `events.Registry`, `messaging.Recorder`, `Consumer` | `RWMutex` | `Recorder.Record` mantiene el cerrojo de lectura mientras llama a los traductores y al almacén (`messaging.go:92-113`): única llamada a código ajeno con cerrojo cogido |
| `metrics/vanilla.Registry` | Cerrojo de familias y uno por familia | Sumas exactas; lectura de indicadores fuera del cerrojo |
| `trace/vanilla` | `Mutex` por span y en el `Recorder` | `End` exporta fuera del cerrojo; los ids del span no cambian tras `Start` |
| `FakeClock`, `MemoryDirectory` | `RWMutex` | — |
| `Host` | Nada (`host.go:16`) | No es seguro entre hilos |
| `approval.Service.Request` | Nada | Comprobar y luego guardar |
| `log/vanilla`, `log.Default` | Nada propio; la sincronización es la de los manejadores de `slog` | En Java habrá que decir quién serializa las líneas (punto 12) |

### 3.3 Catorce puntos que el planificador tiene que cerrar

Cada uno lleva el hecho y **mi opinión** (no del asesor). Ninguno necesita dependencia nueva.

1. **Choque de nombres con `domain.Context`.** Hecho: `authz.Context` se usa donde `domain.Context` es el primer parámetro; el comentario de Go lo llama «AuthorizationContext del contrato v1» (`authz/context.go:43`). Opinión: `AuthorizationContext`, anotado como excepción a C5. Otros choques de nombre simple: `trace.Tracer` y `trace/vanilla.Tracer`; tres `Recorder`; dos `Registry`; `authz.Request` y el agregado `approval.Request`; la función `messaging.Envelope` y el tipo `application.Envelope`; `domain.Envelopes`.
2. **Tipos que Go permite construir sin validar.** Hecho: las pruebas usan permisos mal formados como valores (`authz_test.go:37, 80, 141`) y contextos de autorización por literal (`context_test.go:21`, `pipeline_test.go:114`). Opinión: `Permission` no puede validar en el constructor; el contexto de autorización sí, y esas dos pruebas se adaptan con un humano con party.
3. **Borrar un valor heredado del contexto.** Hecho: `HandleMessage` y el relay llaman a `WithCorrelationID(ctx, m.CorrelationID)` aunque esté vacío (`messaging.go:219`, `outbox.go:113`) y eso tapa la del padre. `Context.with` rechaza `null`. Opinión: hace falta una forma explícita de dejar el valor ausente, con su prueba; si no, un mensaje sin correlación heredaría la del relay.
4. **Segundo caso de aplanado en JSON.** Hecho: `Approved`, `Rejected` y `Cancelled` incrustan `Resolution` además de `EventMeta` (`domain/approval/events.go:45-66`). El códec tiene que subir los dos, sin anotaciones de Jackson en el dominio.
5. **Idempotencia: huella y tipo del resultado.** Hechos: `json.Marshal` ordena las claves de los mapas y un `HashMap` de Java no; la clave lleva `%T` (`idempotency.go:47`); el resultado guardado se decodifica en `Out` sin tener un valor (`:68`). Opinión: el códec de la huella debe ordenar las entradas de mapa; `Idempotent` necesita `Class<Out>` (C3), como `Observed` necesita `Class<In>`; y conviene decir que un almacén de idempotencia no se comparte entre un servicio Go y uno Java.
6. **Fallos técnicos sin centinela.** Hecho: Go devuelve errores sin centinela para la serialización (`events: decoding %s: %w`, `idempotency: encoding request: %w`, `outbox: encoding %s: %w`) y para el tipo inesperado. Opinión: una sola excepción no comprobada del framework para fallos de códec, con la de Jackson como causa; para el tipo inesperado, `IllegalStateException`.
7. **Fábricas de agregados y opciones funcionales.** Hecho: C6 habla de valores; `approval.New` y `Reconstitute` son las primeras fábricas de agregado. Go usa opciones funcionales en `RelayOption`, `orchestration.Option`, `approval.Option`, `trace.StartOption`, `trace/vanilla.Option`. Opinión: un nombre fijo para crear y otro para reconstituir, y constructor por pasos donde haya más de dos opciones. `Execute` puede ser método en Java.
8. **`pkg/time.Clock`.** Hecho: tiene `Since` y `Sleep` (`time/clock.go:10-19`). Opinión: interfaz propia que extiende `InstantSource`, para que un `FakeClock` sirva también de reloj del dominio.
9. **Dependencias opcionales que en Go son nil.** Hecho: `Observed(nil, nil, nil)`, `WithTelemetry`, `WithRelayTelemetry` y `WithExporter(nil)` aceptan nil; `MergedParties` y `CompanyToday` nil significan «ninguna» y «UTC». Opinión: `Optional` o sobrecargas, y `noop()` explícito; `orNoop` pierde sentido.
10. **Cargas en bytes.** Hecho: `OutboxMessage.Payload`, `IdempotencyStore`, `EventDecoder.Decode`, `Envelope.Data`, `State.Payload` y `RequestInput.Payload` son bytes. Opinión: el tipo valor de JSON crudo de §3.1.4, o `String`; nunca `byte[]` en un `record`.
11. **`Validating` y las excepciones que no son de validación.** Hecho: Go convierte cualquier error devuelto por `Validate()`, pero un pánico sigue su curso (`pipeline.go:30-36`). Opinión: convertir sólo `DomainException` que no sea de validación y dejar pasar el resto.
12. **`log/vanilla` sin `slog`.** Hechos: `New(slog.Handler)` y `Slog()` exponen tipos de `slog` (`log/vanilla/vanilla.go:50, 78`); `NewJSON` y `NewText` son los manejadores de `slog` (`:34-47`); el JDK no tiene nada equivalente; lo observable es lo de §1.3. Lo que hay que fijar:
    - **Qué sustituye a `slog.Handler`.** Opinión: una interfaz propia y pequeña en el paquete de log (un destino que recibe un registro con instante, nivel, mensaje, atributos en orden y contexto), con dos implementaciones, JSON y texto, que reproducen las claves `time`, `level`, `msg`, los cuatro nombres de nivel y la forma `clave=valor`. El enriquecimiento desde el contexto se queda en el logger, no en el destino.
    - **Qué sustituye a `Slog()`.** Opinión: desaparece. Su único uso es `slog.SetDefault`, y eso ya lo cubre `Log.setDefault(logger)` de §3.1.8. Se anota como divergencia.
    - **Qué queda como contrato del formato.** Opinión: claves, nombres de nivel y `clave=valor` sí; el formato exacto de la hora y las reglas de comillas de `slog`, sólo en lo que se pueda fijar con ficheros dorados de Go; lo demás se anota.
    - **Quién serializa las líneas** entre hilos: hay que decirlo en el Javadoc y en la tabla de concurrencia.
    - **La clave repetida entre `With` y el contexto** (`:134-142` frente a `:149-151`): portar el comportamiento de Go (sale dos veces) o hacer que gane siempre el explícito. Opinión: que gane el explícito y anotarlo.
    - `Level` pasa a `enum` conservando el orden; los números -4, 0, 4, 8 son de `slog` y no se observan.
13. **`Relay.Run` al cancelarse.** Hecho: sólo termina devolviendo `ctx.Err()` (`outbox.go:285-287`); nunca devuelve nil; no lo llama nadie en la referencia ni tiene prueba. Con C10 y la excepción de cancelación de §3.1.1, un porte literal es un método que **siempre** termina lanzando. Dos formas: (a) literal: lanza `CanceledException` o `DeadlineExceededException`; (b) vuelve con normalidad cuando el contexto termina, y quien llama lee el motivo en el contexto. Opinión mía: (b), porque en Java terminar un bucle de servicio por una parada pedida no es un fallo y obligar a capturar para parar bien invita a tragarse excepciones; pero es una divergencia de contrato y, si se elige, se anota en `docs/correspondencias.md`. En la entrega anterior la di por decidida en §5 sin fundamento: no lo está.
14. **Errores que viajan como valores.** Hecho: `OutboxStore.MarkFailed(ctx, id, cause error)` (`ports.go:88`), `Span.RecordError(err)` (`trace.go:174`), `FinishedSpan.Err` (`trace/vanilla/vanilla.go:26`), `MemoryDirectory.FailWith(err)` (`resolver.go:115`) y `Resolution.Err()` (`authz.go:139`) pasan o devuelven un error sin lanzarlo. Opinión: `Throwable` como parámetro donde se entrega; `Optional` de excepción donde se devuelve, como ya hace `Validation.error()`; y decidir si `Resolution` ofrece además una forma que lance.

Dos hechos menores que afectan al plan: la baja de un indicador y el registro `pendingAges` usan identidad (en Java la rama «no comparable» de `outbox.go:159-163` desaparece), y ese mapa global retiene los relays para siempre también en Go.

---

## 4. Hechos y opiniones, y lo no comprobado

**Hechos** (comprobados en los ficheros citados o ejecutados): todo §1; las referencias de línea de §3; la columna «Qué protege Go» de §3.2; que `./mvnw -q verify` pasa con JDK 25; que Jackson no está en `pom.xml`; los recuentos de pruebas; que `Relay.Run` no tiene llamadores ni pruebas (búsqueda en toda la referencia).

**Opiniones:** las recomendaciones de §3.1 son del asesor; la opinión de cada punto de §3.3 es mía, incluidas la de `log/vanilla` (12) y la de `Relay.Run` (13); la columna «¿Encaja?» de §2.

**No comprobado:**

- No he ejecutado Go: los bordes de `json.Valid`, de `strconv.FormatFloat(v, 'g', -1, 64)`, la salida exacta de `json.Marshal` y la de los manejadores de `slog` (formato de la hora, cuándo pone comillas el de texto, orden de las claves) hay que generarlos con Go 1.27.0. De `slog` sólo afirmo como hecho lo que comparan las pruebas.
- **Nada de Jackson:** ni la versión, ni si trae `Optional` y `java.time` dentro o hacen falta artefactos además del núcleo, ni el orden de las propiedades de un `record`, ni cómo aplanar sin anotaciones en el dominio. El planificador tiene que cerrarlo con la documentación de la versión que fije y decir qué artefactos necesita.
- Que PIT dé resultados estables con pruebas de varios hilos, y cuánto tarda.
- Que `HttpServer` del JDK escriba la cabecera `Content-Type` tal como la compara la prueba.
- No he leído enteros `persistence/memory/memory_repo.go` (sólo `:73-162`), `testing/repotest/suite.go`, `testing/testkit/idsfilter.go` ni los documentos `docs/` de la referencia; de `docs/OBSERVABILIDAD.md` sólo las líneas sobre el log. `docs/APROBACIONES.md`, que cita `approval.go:6`, no está en la referencia.
- El «contrato de autorización v1» de C# no está en ningún repositorio que pueda leer: la forma JSON del contexto de autorización sale sólo de las etiquetas de Go.
- El mensaje de `ValidationException` frente al que comparan `ids_test.go:62` y `:97` lo doy por portado en la tarea del dominio.

---

## 5. Para contar a Javier (ninguna bloquea)

1. **Alcance de la serialización:** llega Jackson, pero `Money`, `Date` y `ValidPeriod` seguirían en `BACKLOG.md`.
2. **Convenciones nuevas que afectan a Theros o a operación:** una constante `TYPE` por evento y registro con nombre y clase; indicadores `jvm.threads`, `jvm.memory.heap`, `jvm.gc.cycles`; el log deja de apoyarse en `slog` y pasa a un destino propio con el mismo formato de claves y niveles; y, si se acepta, `AuthorizationContext` en vez de `Context` en `authz`.
3. **Divergencias que se propondrán en el plan** (son opinión hasta que el plan las fije): la ventana de la caché se cierra; Broker, Host y el códec envuelven la excepción original como causa; `Slog()` desaparece; y cómo termina `Relay.run` al cancelarse (§3.3, punto 13).

Comprobación de la línea base, con JDK 25 en `JAVA_HOME`:

```
.\mvnw.cmd -q verify
```

No debe imprimir nada.
