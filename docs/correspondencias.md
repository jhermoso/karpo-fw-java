# Correspondencias Go ↔ Java

Referencia: `karpo-fw-go` v0.5.0 (`73b0cb0`); `pkg/domain` idéntico al de v0.3.0. Las rutas de Go
sin prefijo son relativas a `pkg/domain/` de la referencia en §2.1–§2.6 y a `pkg/` en el resto.

Este documento dice, para cada cosa portada, a qué corresponde en Go y en qué se aparta. Manda el
contrato, no la forma (`CLAUDE.md`, «La regla de fidelidad»). Las convenciones de §1 valen para el
resto del framework: una tarea posterior las sigue, y cambiarlas es una decisión de Javier.

## 1. Convenciones

| N.º | Convención | Regla | Por qué |
|---|---|---|---|
| C1 | **Contexto** | `context.Context` → `domain.Context`, objeto inmutable explícito, **primer parámetro** de toda operación que en Go lo recibe. Nunca estado ambiental (`ThreadLocal`, `ScopedValue`). Lleva valores, cancelación y plazo: `withCancel()`, `withTimeout(Duration)`, `isDone()`, `throwIfDone()`, `remaining()`, `awaitDone(Duration)`, `without(Key)`. Cancelar no interrumpe hilos (div. 21) | Es lo que hace Go, y deja a la vista de qué depende cada operación |
| C2 | **Errores** | Jerarquía sellada de excepciones no comprobadas, una clase por centinela. Véase §1.1 | `errors.Is` pasa a ser `catch`; los datos del error viajan en la excepción |
| C3 | **Genéricos** | `Class<T>` explícito sólo donde Go decide comportamiento por el tipo en ejecución sin tener un valor. Véase §1.2 | Java borra los tipos genéricos |
| C4 | **Ausencia** | No hay instancias «cero». Retornos opcionales con `Optional`; ningún parámetro ni retorno es `null`. Un `null` donde Go valida el cero lanza esa misma `ValidationException` (`currency/required`, `name/required`, `justification/required`, `partyId/required`, `from/required`, `factId/required`, `country/required`); en el resto, `NullPointerException`. Conservan `isZero()`: `Identifier`, `UUID`, `LongID`, `Premises` | El valor cero es un rasgo de Go; en Java la ausencia se dice con `Optional` |
| C5 | **Nombres** | Los nombres de **tipo** se conservan (`UUID`, `LongID`, `IBAN`, `URL`, `ValidPeriod`…), salvo: sufijo `Error` → `Exception`; choque con palabra reservada (`Status.Final()` → `isFinal()`, `vanilla.Default()` → `standard()`, `log.Default()` → `Log.defaultLogger()`); choque de nombre simple con otro tipo que el mismo fichero del framework tiene que usar: `authz.Context` → `AuthorizationContext` (choca con `domain.Context`; es el nombre de C# y el del comentario de Go, `authz/context.go:43`; propuesto a `karpo-fw-go`), `authorization.Resolver` → `DirectoryResolver` y `trace/vanilla.Tracer` → `VanillaTracer` (sólo en Java: no hay alias de importación). Se conservan `Registry`, `Recorder` y `Request`, que nunca coinciden en un fichero. Los **métodos**, en lowerCamel con los acrónimos como palabra (`baseUuid()`, `isZero()`). Aritmética y comparación con el nombre del JDK (`subtract`, `multiply`, `negate`, `compareTo`, `size`) | Mismo concepto, forma de Java |
| C6 | **Fábricas y constructores** | `NewX`/`MustX` de un **valor** → una fábrica estática `X.of(...)` que lanza; `ParseX` → `X.parse`. Los `record` validan y normalizan además en su constructor canónico. Van con **constructor público**: (a) las excepciones; (b) los componentes mutables con estado (`Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`), cuyo `new` equivale al valor cero útil de Go; su reconstrucción desde persistencia es `X.restored(...)`. Las clases base abstractas, con constructor protegido | `Must*` existe en Go porque el error se devuelve; en Java la fábrica ya lanza |
| C7 | **`record` o clase** | `record` cuando el constructor canónico puede validar y normalizar los componentes tal como llegan. Clase final con constructor privado y `equals`/`hashCode`/`toString` propios cuando no | Un `record` no puede esconder su constructor |
| C8 | **Texto** | `String()` → `toString()`, que devuelve el texto canónico. `MarshalText`/`UnmarshalText` → `toString()` y la fábrica. La forma en el cable (JSON, `""` ↔ ausente, nombres de campo, `omitempty`) está en §1.4 y vive en el paquete `json`; el dominio sigue usando sólo el JDK | El dominio sólo usa el JDK |
| C9 | **Igualdad** | `Equal` → `equals`/`hashCode` con la misma semántica. `Equaler[T]` (`value_object.go:25-27`, sin usuarios) desaparece | En Java la igualdad por valor es `equals` |
| C10 | **Retornos dobles** | `(valor, ok)` → `Optional`; `(valor, error)` → valor o excepción | — |
| C11 | **Adaptadores de función** | `FactoryFunc`, `UnitOfWorkFunc`, `ValidatorFunc` desaparecen: las interfaces son `@FunctionalInterface` | Una lambda ya es la interfaz |
| C12 | **Sellado** | Método no exportado de Go → `sealed` o miembro con acceso de paquete | — |
| C13 | **Decimales** | `BigDecimal`. La escala de un resultado no es contrato; el texto canónico se obtiene con `Decimals`. Nunca `BigDecimal.toString()`, `equals` ni `divide` sin escala | `BigDecimal.equals` distingue `10.0` de `10.00` y `toString` puede escribir exponente |
| C14 | **Tiempo** | `time.Time` → `Instant` (sin zona: `.UTC()` no aplica); `Duration`, `ZoneId`, `DayOfWeek`, `Month`; `Clock` → `java.time.InstantSource` | — |
| C15 | **Varargs y listas** | Varargs genéricos sólo en métodos `static` o `final` con `@SafeVarargs`; en métodos de interfaz, `List<…>` | Evita avisos de contaminación del montón en quien llama |
| C16 | Fábricas de agregado | `New` → `X.create(...)` (valida y levanta eventos); `Reconstitute` → `X.reconstitute(id, state)` (no valida ni levanta eventos) | Punto 7 |
| C17 | Opciones funcionales | `...Option` → `record` inmutable `Options` anidado en el tipo que configura, con constante `DEFAULTS` y métodos `withX(...)`. Una sola opción → un parámetro `Optional` | Punto 7 |
| C18 | Nombre de tipo de evento | **Explícito (decisión de Javier, 2026-12-07).** Cada evento declara `public static final String TYPE` y `eventType()` la devuelve. Todo registro por tipo recibe **nombre y `Class<E>`**. `events.TypeOf` y `messaging.TypeOf` desaparecen. Go saca el nombre de un valor cero del tipo, que Java no tiene. C# no sirve de referencia: usa el nombre de la clase (`GetType().Name`) con un registro por reflexión, y su `EventType` no admite el punto de `approval.requested` | Asesor 2; decisión 7 |
| C19 | Dependencias opcionales | Nunca `null`. Donde Go acepta nil para «sin destino» se pasa `Tracer.noop()`, `Meter.noop()` o `Log.discard()`; donde nil significa «ninguno», `Optional`. `OrNoop` desaparece | Punto 9 |
| C20 | Varios fallos a la vez y envolturas | Se lanza el primero y los demás se le añaden con `addSuppressed` (nunca a sí mismo). Un prefijo de contexto de Go (`recording events: %w`…) **no se añade**: se relanza la excepción original. **Sólo tres fronteras envuelven, como en Go,** con la original como causa: `EventsNotPublishedException`, `DeliveryException` (broker) y `ModuleException` (host). **El desenlace se clasifica por el tipo exterior, sin recorrer causas.** Donde C# tiene equivalente coincide (clasifica por el tipo exterior y de varios fallos manda el primero); las tres fronteras no existen en C# y ahí se sigue a Go. Única diferencia con Go: divergencia 26. **Precisa la frase de §1.1,** que queda así: «Las excepciones de dominio no se envuelven **para añadir contexto**: quien lo necesita lanza otra de la misma categoría con detalle. Sólo se envuelve donde la frontera cambia el significado del fallo (C20)» | Asesor 7; divergencia 2; decisión 7 |
| C21 | Bytes | `[]byte` que lleva JSON → `domain.RawJson`; nunca `byte[]` en un `record` | Punto 10 |
| C22 | Errores como valores | Un error que se entrega es un parámetro `Throwable`; uno que se devuelve, `Optional<…Exception>` más un método que lanza (`Resolution.error()` y `orThrow()`). Una `Validation` que Go recibe para acumular **se sigue recibiendo** (`Ids.parse`) | Punto 14 |
| C23 | Funciones de paquete | Van a una clase final contenedora con el nombre del concepto (`Contexts`, `Outcomes`, `Ids`, `Merged`, `Authz`, `Pipeline`, `Messaging`, `Events`, `Traces`, `Metrics`, `Log`, `Approvals`) | — |
| C24 | Concurrencia | Cada tipo que se comparte entre hilos dice su política en el Javadoc de la clase y en la tabla nueva de §6 de `docs/correspondencias.md`. Las llamadas a código ajeno se hacen sin cerrojo cogido | Asesor 6 |

### 1.1 C2 — Errores

Go tiene ocho centinelas (`errors.go:12-30`) y los usa de cuatro formas. Las cuatro tienen forma Java:

| Forma en Go | Ejemplo | Forma en Java |
|---|---|---|
| (1) Tipo con datos que coincide con un centinela | `NotFound(kind, id)`, `Conflict(…)`, `&ValidationError{…}`, `Violation(code, msg)` | Constructor **con datos** de la clase de la categoría: `new NotFoundException(kind, id)` |
| (2) Centinela con texto libre: `fmt.Errorf("%w: …", ErrX)` | `fmt.Errorf("%w: aggregate kind must not be empty", ErrInvalidIdentity)` | Constructor **con detalle**: `new InvalidIdentityException("aggregate kind must not be empty")`. Mensaje = texto del centinela + `": "` + detalle, idéntico al de Go |
| (3) Centinela desnudo | `return nil, domain.ErrValidation` | Constructor **sin argumentos**: `new ValidationException()`. Mensaje = texto del centinela |
| (4) Subcentinela que envuelve un centinela y se comprueba por los dos | `approval.ErrPending` → `ErrConflict` | **Subclase** de la clase de la categoría, declarada en el paquete del subcentinela: `final class PendingException extends ConflictException` |

Reglas:

- **Jerarquía no comprobada.** `abstract sealed class DomainException extends RuntimeException`
  permite exactamente ocho clases de categoría, una por centinela, `non-sealed` y no finales. El
  conjunto de categorías es cerrado (un `switch` de patrones sobre `DomainException` con las ocho
  es exhaustivo, y una novena rompe la compilación); dentro de una categoría cualquiera puede
  añadir subclases.
- **Los datos de la forma (1) son opcionales en el tipo**, porque las otras formas no los tienen:
  `kind()`, `id()`, `reason()`, `code()` devuelven `Optional`; `expectedVersion()`, `OptionalLong`;
  `errors()`, una lista que puede estar vacía. Es el equivalente de `errors.As(err, &nf)`, que en
  Go también puede fallar para un error que sí coincide con el centinela.
- `errors.Is(err, ErrX)` → `catch (XException e)` o `instanceof`.
- **Las excepciones de dominio no se envuelven para añadir contexto**: quien lo necesita lanza otra
  de la misma categoría con detalle. Sólo se envuelve donde la frontera cambia el significado del
  fallo (C20). Una causa técnica se conserva con `initCause`.
- Conservan la traza (no se suprime sin medir; `BACKLOG.md`).
- Las capas que usen `CompletableFuture` o ejecutores desenvuelven
  `CompletionException`/`ExecutionException` en su frontera.

### 1.2 C3 — Genéricos

- La operación Java recibe **`Class<T>` como parámetro explícito, justo después del contexto**,
  cuando Go obtiene el tipo de `T` en ejecución para decidir comportamiento o sin tener un valor de
  ese tipo: `reflect.TypeFor[T]()`, registros por tipo, `switch` de tipo sobre `T`. Los casos
  conocidos están todos fuera del dominio (eventos, mensajería, repositorios).
- Cuando Go lee el tipo de **un valor que la operación ya tiene** (`%T` de un argumento,
  `reflect.TypeOf(a)`), Java usa `valor.getClass()` y no se añade parámetro.
- Cuando Go sólo usa `T` en compilación, no se añade nada.
- **En el dominio ninguna firma recibe `Class<T>`.** Los cuatro usos de tipo en ejecución:
  `entity.go:34-35` (el mensaje de identidad nula usa `id.getClass().getName()`; divergencia 11);
  `entity.go:49` (`a.getClass() == b.getClass()`); `spec/expr.go:161` (inalcanzable con una interfaz
  sellada: desaparece); `traits/helpers.go:16-26` (divergencia 14).

### 1.3 Datos de la cadena de herramientas (medidos en la tarea «dominio»)

- JaCoCo 0.8.16, PIT 1.30.2 con `pitest-junit5-plugin` 1.2.3 y JUnit 5.14.5 funcionan con JDK 25.
- **PIT corre con la región turca**, igual que las pruebas: `pitest-maven` lee el `argLine` de
  surefire, resuelve `@{argLine}` y desactiva por su cuenta el agente de JaCoCo.
- JaCoCo **no cuenta** como líneas el constructor privado vacío de una clase de utilidades ni los
  métodos generados de un `record`.

### 1.4 JSON (paquete `json`)

`Json.encode`, `decode`, `decodePage`, `fingerprint` y `requireShape` sobre un único `JsonMapper`
de Jackson 3.2.4, inmutable y compartido. Ningún valor por defecto de Jackson decide una forma:
sólo llega a Jackson lo que tiene regla. «El mismo documento» es igualdad de árbol, no de bytes.
Dos diferencias al escribir que no cambian el árbol leído: Java escribe siempre `[]` donde Go
escribe `null` para un slice nil, y las claves van en orden alfabético. El dominio no lleva
anotaciones de Jackson; los tipos de `application` llevan sólo anotaciones (divergencia 44).

Las catorce reglas:

1. `record` → objeto; el nombre de la propiedad es el del componente (coincide con la etiqueta de Go), salvo `@JsonProperty` (aplicación) o la tabla de la regla 14 (dominio).
2. **Aplanado de `EventMeta`:** si el `record` tiene un componente de tipo `EventMeta`, sus cinco claves van al nivel superior. Se hace sobre el árbol, en `encode` y `decode`. Es el único aplanado (divergencia 38).
3. **Al escribir manda la etiqueta de Go del campo, no el tipo Java.**
   - Con `omitempty` u `omitzero`, el valor cero de Go **no escribe la clave**: un `Optional`/`OptionalLong` vacío, **una lista vacía** (`countries`, `regions`, `changes`, `events`, `requestedOrganizationIds`) y **un booleano falso** (`internalPolicy`).
   - **Sin** la etiqueta, la clave se escribe siempre: una lista vacía sale `[]`, un entero `0` sale `0` (`AuditRecord.aggregateVersion`), y un opcional de Java sale con el valor cero de Go: `""` para `Envelope.id` y `Envelope.subject`, y el UUID todo ceros para `Actor.partyId` (su `omitempty` no omite nada: es un array).
   - El constructor repasa la etiqueta de Go de **cada** componente opcional, lista o booleano que porta y lo dice en su fila de §2 de correspondencias.
4. **Al leer.**
   - Clave ausente, `null`, **cadena vacía `""` para `Optional<String>`** y para un opcional de un tipo de texto (reglas 5, 8, 9, 13), `0` para `OptionalLong` con `omitempty` de Go (`aggregateVersion` de `EventMeta`) y el UUID todo ceros para `Optional<UUID>` → vacío. Así un documento escrito por Go, que nunca distingue «falta» de «valor cero», se lee igual venga como venga.
   - **Clave ausente cuya etiqueta de Go lleva `omitempty`/`omitzero`** → el valor cero: lista vacía, `false`.
   - **`null` en una lista o un mapa obligatorios → vacío.** Go escribe un slice nil como `null` (`grants`, `permissions`, `effectiveOrganizationIds`, `items`).
   - **`null` en un `RawJson` obligatorio** (`Envelope.data`, sin `omitempty`, `integration.go:37`) es el valor JSON `null`: `RawJson("null")`, como `json.RawMessage`. «`null` → vacío» vale sólo para `Optional<RawJson>` (`payload,omitempty`).
   - `null` o ausencia en cualquier otro componente obligatorio: `JsonCodecException` (regla 10), salvo donde la regla 14 dice otra cosa (`Money.currency`, `ValidPeriod.from`, `Actor.partyId`, las piezas de `Premises`).
5. `domain.UUID` y las subclases de `UuidIdentifier` → cadena canónica. `LongID` → número. **Una subclase de `LongIdentifier` → `{"LongID": n}`**, que es lo que escribe Go para `struct{ domain.LongID }` (ejecutado; `identifier.go:169-170`); al leer, un objeto con la clave exacta `LongID`. Al leer un identificador con tipo se usa el constructor de un argumento (`UUID` o `long`) de la clase concreta; si no existe, `JsonCodecException`.
6. `Instant` → RFC 3339 en UTC con `Z` y la fracción sin ceros finales (como `time.RFC3339Nano`); al leer, cualquier desplazamiento.
7. `RawJson` → el valor incrustado; al leer, el subárbol reescrito compacto.
8. **Vocabulario de texto del dominio** (los trece tipos que en Go tienen `MarshalText`): cadena con **el texto que escribe `MarshalText` de Go**; al leer, la fábrica desde `String`.
   - `Name`, `Description`, `Remark`, `Tag`, `CountryCode`, `CurrencyCode`, `RegionCode`, `Email`, `Phone`, `URL`, `IBAN`, `Date`: `toString()`; fábrica `of` (`Date.parse`).
   - **`Percentage` es la excepción:** `MarshalText` escribe los puntos sin `%` (`vocab/percentage.go:53-54`) y `toString()` da `"21%"`. Se escribe `Decimals.toPlain(points())` y se lee con `Percentage.of(String)`.
   - Una entrada que la fábrica rechaza es `JsonCodecException` con la excepción de dominio como causa.
9. `approval.Action` y `approval.Status` → cadena (`Action` sin validar al leer, como Go; `Status` con texto desconocido lanza, div. 48).
10. Propiedades desconocidas al leer: se ignoran (`messaging_test.go:121`). **Propiedad obligatoria ausente → `JsonCodecException`** (divergencia 46). Las claves se emparejan distinguiendo mayúsculas (divergencia 46, a).
11. Propiedades en orden alfabético y entradas de mapa ordenadas por clave (determinismo de la huella). Una lista que se escribe es siempre `[]`, nunca `null` (Go escribe `null` para un slice nil: anotado en §1.4).
12. **Lista cerrada: tiene forma JSON sólo**
    - `String`, `boolean`, `int`, `long`, `double` y sus envoltorios;
    - `BigDecimal` (regla 13), `Instant` (regla 6), `Optional<X>` y `OptionalLong` (reglas 3 y 4);
    - `List<X>`, `Map<String, X>` y `Page<X>` con `X` admitido;
    - un `enum` con texto declarado: un método `@JsonValue`, o `approval.Status` (regla 9);
    - los tipos de las reglas 2, 5, 7, 8 y 9: `EventMeta`, `domain.UUID`, `LongID`, las subclases de `UuidIdentifier` y `LongIdentifier` de cualquier paquete, `RawJson`, los trece de texto, `Action`, `Status`;
    - **los catorce tipos del dominio de la regla 14:** `Money`, `ValidPeriod`, `Actor`, `FactReference`, `Identification`, `RegulationSource`, `AuditStamp`, `FieldChange`, `FieldError`, `Page`, `DocumentKind`, `LanguageCode`, `TagSet`, `Premises`;
    - `Object`, **sólo** como tipo de `FieldChange.oldValue` y `newValue`: el valor es dinámico y su clase en ejecución tiene que estar admitida (se comprueba al escribir);
    - un tipo con un método `@JsonValue` cuyo tipo de retorno esté admitido (`Permission`);
    - un `record`, o una clase final con un `@JsonCreator`, **de fuera de `domain`, `domain.vocab`, `domain.spec`, `domain.traits` y `domain.approval`**, cuyos componentes (o parámetros del `@JsonCreator`) estén todos admitidos, recursivamente (así entra `AuditRecord`);
    - de `domain.approval`, que es un paquete cerrado, sólo los `record` `Requested`, `Approved`, `Rejected`, `Cancelled` y `Target`, registrados uno a uno, además de `Action` y `Status`.

    **Todo lo demás lanza `JsonCodecException`** («type X has no JSON form»), al escribir y al leer. En particular: `Duration`, `LocalDate` y el resto de `java.time`; `byte[]` y cualquier otro array; `float`, `short`, `byte`, `char`, `BigInteger`; `Set` y cualquier otra colección; `Map` de clave no `String`; un `enum` sin texto declarado; `Object` fuera de `FieldChange`; una interfaz o clase abstracta como tipo de un componente (no hay polimorfismo); una variable de tipo sin resolver o un comodín (también `Page` sin su argumento); y cualquier tipo de los cinco paquetes de dominio cerrados sin regla: `Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`, `PageRequest`, los tipos de `spec`, los agregados, `approval.State` y `Action.Segments`. En Go ninguno es contrato de cable: son piezas internas de un agregado (campos no exportados, reconstruidas con `RestoredX`), llevan funciones, o no tienen etiquetas ni dorado. Un `record` de dominio nunca sale como objeto por omisión.
13. **`BigDecimal`** (el `vocab.Decimal` de Go, C13) → **cadena JSON** con `Decimals.toPlain` (nunca `toString()`); Go escribe `"12.5"` para `12.50` (ejecutado). Al leer: una cadena o un número JSON —shopspring acepta los dos—, tomando el texto del número tal como viene, sin pasar por `double`, y analizándolo con `Decimals.parse`; un exponente lanza (divergencia 47). Tras la ida y vuelta se compara con `Decimals.equal`.
14. **Tipos del dominio con forma JSON en Go, uno a uno** (tabla siguiente). Cada forma es la de Go, ejecutada. Al leer se construye con el constructor canónico o la fábrica pública del tipo: revalida y normaliza (divergencia 49); lo que el tipo rechaza es `JsonCodecException` con la excepción de dominio como causa.

| Tipo Java | Go | Escribe | Lee |
|---|---|---|---|
| `Money(amount, currency)` | `vocab/money.go:149-170` (`MarshalJSON`) | `{"amount": regla 13, "currency": regla 8}` | `new Money(amount, currency)`. `currency` ausente, `null` o `""` → se construye con `null`: causa `ValidationException` `currency/required`, como Go. `amount` ausente → div. 46 (Go deja 0) |
| `ValidPeriod(from, Optional to)` | `vocab/period.go:130-150` (`MarshalJSON`) | `from` (regla 6); `to` sólo si está (`omitempty`) | Constructor canónico. `from` ausente o `null` → se construye con `null`: causa `from/required`; `to` anterior → causa `to/range`. El periodo vacío `[t, t)` va y vuelve |
| `Actor` (clase final) | `vocab/actor.go:13-14` | `{"partyId": cadena, "name": …}`; **`partyId` siempre**, el UUID todo ceros para `Actor.SYSTEM` | `partyId` ausente, `null` o todo ceros: si `name` es `System` → `Actor.SYSTEM`; con otro nombre → `JsonCodecException` (divergencia 49). Si no, `Actor.of(partyId, name)` (recorta y valida). `"partyId":""` lanza, como en Go |
| `FactReference(factId, typeCode)` | `vocab/fact.go:13-14` | `factId` (cadena) y **`factTypeCode`** (el componente se llama `typeCode`) | Constructor canónico (valida; código a mayúsculas) |
| `Identification(kind, country, number)` | `vocab/identification.go:25-27` | `kind` (cadena de `DocumentKind`), `country` (regla 8), `number` | Constructor canónico (normaliza y valida con las reglas de documento; Go no valida al leer) |
| `RegulationSource(name, Optional description, countries, regions, internalPolicy, Optional justification)` | `vocab/regulation.go:66-71` | `name`; `description` y `justification` sólo si están (`omitzero`); `countries` y `regions` sólo si no están vacías (`omitempty`); `internalPolicy` sólo si es `true` (`omitempty`). El mínimo es `{"name":"Ley"}` | Ausentes → vacío, `[]`, `false`. Constructor canónico (política interna sin justificación y región fuera de los países lanzan) |
| `AuditStamp(createdAt, createdBy, Optional modifiedAt, Optional modifiedBy)` | `traits/audit.go:11-14` | `createdAt`, `createdBy` (un `Actor`); `modifiedAt` y `modifiedBy` sólo si están (`omitzero`) | Constructor canónico |
| `FieldChange(field, Optional<Object> oldValue, Optional<Object> newValue)` | `traits/audit.go:73-75` | `field`; **`old`** y **`new`** sólo si están (`omitempty` de un `any`: sólo omite nil; `""` y `0` **se escriben**). El valor se escribe con la regla de su clase en ejecución (`Money` → objeto, decimal → cadena, `UUID` → cadena, `Instant` → cadena…); una clase sin regla lanza | Como `any` de Go: cadena → `String` (**`""` es un valor, no vacío**); booleano → `Boolean`; número → `Double` (`float64`); objeto → `Map<String, Object>` y array → `List<Object>`, inmutables y recursivos; `null` o ausente → vacío. Como en Go, un valor con tipo no vuelve con su tipo |
| `FieldError(field, code, message)` | `errors.go:66-68` | Las tres claves | Constructor canónico |
| `Page<T>(items, total, number, size, totalPages)` | `page.go:53-57` | Las cinco claves; `items` siempre (`[]` si está vacía); los elementos, con la regla de su clase en ejecución | `Json.decodePage(json, Class<T>)`, o como componente `Page<X>` de un `record`. `items` `null` → vacía. Constructor canónico: no recalcula `totalPages` |
| `DocumentKind(value)` | `vocab/identification.go:9` (`type DocumentKind string`) | Cadena con `value()` | `new DocumentKind(texto)`: conjunto abierto, como Go |
| `LanguageCode(value)` | `vocab/language.go:6` (campo no exportado, sin `MarshalText`) | **`{}`**, sea cual sea el código | Un objeto: en un `Optional<LanguageCode>` → vacío; como componente obligatorio → `JsonCodecException` (no hay `LanguageCode` cero; div. 46, b). Una cadena → `JsonCodecException`, como Go |
| `TagSet` (clase final) | `vocab/tag.go:54` (campo no exportado, sin `MarshalJSON`) | **`{}`**, tenga las etiquetas que tenga | Un objeto → `TagSet.EMPTY` (el valor cero de Go). Un array → `JsonCodecException`, como Go |
| `Premises(number, qualifier, block, portal, staircase, floor, door)` | `vocab/premises.go:16-24` (sin etiquetas) | Las siete claves **con mayúscula inicial** —`Number`, `Qualifier`, `Block`, `Portal`, `Staircase`, `Floor`, `Door`—, siempre todas, `""` incluidas | Clave ausente o `null` → `""` (el tipo conserva su valor cero, C4). Sin normalizar, como Go. Una clave en minúscula no se reconoce (divergencia 46, a) |

**Qué hace Java con las formas accidentales de Go** (`LanguageCode`, `TagSet`, `Premises`, `LongIdentifier` y el `partyId` del actor de sistema): **las reproduce.** Es lo fiel, y con el criterio de Javier (las mismas convenciones en todos los lenguajes; si una está mal, el error está en la convención) el arreglo le toca a Go: queda propuesto en `BACKLOG.md`. Argumentos, comprobados ejecutando Go:

- Si Java escribiera `"es"` o `["a","b"]`, un consumidor Go **rechazaría el documento entero** (`cannot unmarshal string into Go value of type vocab.LanguageCode`). Con `{}` los dos lenguajes se leen.
- Reproducir `{}` es reversible: no guarda ningún dato, así que cambiar la forma más adelante no deja documentos que migrar.
- Consecuencia que hay que conocer: **el código de idioma y las etiquetas no viajan** en un evento, en ninguno de los dos lenguajes, y un `LanguageCode` obligatorio en un evento Java se escribe pero no se puede volver a leer. Regla para Theros hasta que Go lo arregle: en eventos y mensajes, ni `LanguageCode` ni `TagSet`; si hace falta el dato, `String` o `List<Tag>`.
- Va a Javier como decisión 1 de §10, por si prefiere apartarse ya.

### 1.5 Concurrencia (C24)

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

## 2. Correspondencias símbolo a símbolo

### 2.1 `internal` (no existe en Go)

`GoText` reproduce comportamiento observado y documentado de Go (la lista de espacios, la forma de
`%q`, el plegado); no traduce código de Go. Es pública por necesidad (no hay módulos) y no es API.

| Java | Go |
|---|---|
| `GoText.isSpace`, `trimSpace`, `fields`, `collapseSpaces` | `unicode.IsSpace`, `strings.TrimSpace`, `strings.Fields`, `strings.Join(strings.Fields(s), " ")` |
| `GoText.toUpper`, `toLower` | `strings.ToUpper`, `strings.ToLower` |
| `GoText.equalFold` | `strings.EqualFold` |
| `GoText.runeCount`, `utf8Length` | `utf8.RuneCountInString`, `len(s)` |
| `GoText.isWellFormed` | Sin equivalente exacto; lo más parecido es `utf8.ValidString` (divergencia 20) |
| `GoText.compareCodePoints` | `strings.Compare`, `<` entre cadenas |
| `GoText.quote` | `%q` de `fmt` |
| `GoText.isControl`, `containsControl` | `unicode.IsControl`, `strings.ContainsFunc(s, unicode.IsControl)` |

### 2.2 `domain` (Go `pkg/domain`)

| Go | Java |
|---|---|
| `Identifier` (`IsZero`, `String`) | `Identifier` (`isZero()`, `toString()`) |
| `UUIDBacked.BaseUUID`, `LongBacked.BaseLong`, `DateBacked.BaseDate` | `UUIDBacked.baseUuid()`, `LongBacked.baseLong()`, `DateBacked.baseDate()` (devuelve `LocalDate`) |
| `UUID` (`[16]byte`) | `record UUID(long mostSigBits, long leastSigBits)`; el valor cero es `UUID.NIL` |
| `NewUUID` | `UUID.generate()` (UUID v7 monótono) |
| `ParseUUID`, `MustParseUUID` | `UUID.parse` (C6) |
| `UUIDFromBytes`, `UUID.Bytes` | `UUID.fromBytes`, `bytes()` |
| `UUID.IsZero`, `BaseUUID`, `String` | `isZero()`, `baseUuid()`, `toString()` |
| `UUID.MarshalText`, `UnmarshalText` | `toString()` y `UUID.parse` (C8) |
| `LongID` (`IsZero`, `BaseLong`, `String`) | `record LongID(long value)` (`isZero()`, `baseLong()`, `toString()`) |
| Identificadores con tipo propio (`type PartyID struct{ domain.UUID }`, por incrustación) | Clases base `UuidIdentifier` y `LongIdentifier` (añadido, divergencia 10): igualdad por clase exacta y valor |
| `Entity[ID]` (`ID`) | `Entity<ID>` (`id()`) |
| `BaseEntity`, `NewBaseEntity` | `abstract class BaseEntity<ID>` con constructor protegido |
| `SameIdentity` | `Entity.sameIdentity(a, b)` |
| `AggregateRoot[ID]` (`AggregateType`, `Version`, `PendingEvents`, `ClearEvents`, método sellado) | `sealed interface AggregateRoot<ID>` que sólo permite `BaseAggregateRoot` (C12) |
| `BaseAggregateRoot`, `NewBaseAggregateRoot` | `abstract class BaseAggregateRoot<ID>` con constructor protegido; sus métodos son `final` |
| `AggregateType`, `Version`, `IsNew`, `PendingEvents`, `ClearEvents` | `aggregateType()`, `version()`, `isNew()`, `pendingEvents()` (copia inmutable), `clearEvents()` |
| `Raise`, `NewEventMeta` (método) | `raise`, `newEventMeta()`, `protected` (divergencia 15) |
| `MarkPersisted` | `AggregateRoot.markPersisted(agg, version)` |
| `Event` (`EventType`, `Meta`) | `Event` (`eventType()`, `meta()`) |
| `EventMeta` (struct) | `record EventMeta(eventId, occurredAt, Optional aggregateType, Optional aggregateId, OptionalLong aggregateVersion)` |
| `NewEventMeta()` de paquete | `EventMeta.create()` |
| `EventMeta.Meta()` (para satisfacer `Event` por incrustación) | Desaparece: un evento Java es un `record` con un componente `meta` |
| `Clock`, `Now`, `SetClock` y su función de restauración | `java.time.InstantSource` (C14), `DomainClock.now()`, `DomainClock.set(source)` y `DomainClock.Restore` (`AutoCloseable`) |
| `ClipBytes`, `EnvelopeKey`, `MaxEnvelopeKey` | `Envelopes.clipBytes`, `Envelopes.envelopeKey`, `Envelopes.MAX_ENVELOPE_KEY` |
| `ErrNotFound`, `ErrConflict`, `ErrValidation`, `ErrRuleViolation`, `ErrUnauthorized`, `ErrForbidden`, `ErrInvalidIdentity`, `ErrUnsupported` | `NotFoundException`, `ConflictException`, `ValidationException`, `RuleViolationException`, `UnauthorizedException`, `ForbiddenException`, `InvalidIdentityException`, `UnsupportedException`, todas bajo `DomainException` (§1.1) |
| `NotFoundError`, `NotFound(kind, id)` | `new NotFoundException(kind, id)`; `kind()`, `id()` |
| `ConflictError`, `Conflict(kind, id, expectedVersion, reason)` | `new ConflictException(kind, id, expectedVersion, reason)`; `kind()`, `id()`, `expectedVersion()`, `reason()` |
| `ValidationError` (`Errors`), `FieldError` | `new ValidationException(List<FieldError>)`, `errors()`; `record FieldError(field, code, message)` |
| `RuleViolationError` (`Code`, `Message`), `Violation(code, message)` | `new RuleViolationException(code, message)`; `code()`, `message()` |
| `Error()`, `Is()` de cada tipo de error | `getMessage()` (mismo texto) y la propia jerarquía de clases |
| `Validation` (`Add`, `Require`, `Merge`, `HasErrors`, `Err`) | `Validation` (`add`, `require`, `merge`, `hasErrors`, `error()` que devuelve `Optional<ValidationException>`); añadidos `attempt` y `throwIfInvalid` (divergencia 10) |
| `Factory[T, P]` (`Create`) | `@FunctionalInterface Factory<T, P>` (`create(ctx, params)`) |
| `FactoryFunc`, `UnitOfWorkFunc`, `ValidatorFunc` | Desaparecen (C11) |
| `Validator[T]` (`Validate`), `ValidateAll` | `Validator<T>` (`validate`), `Validator.validateAll(candidate, validators...)` |
| `DefaultPageSize`, `MaxPageSize` | `PageRequest.DEFAULT_PAGE_SIZE`, `PageRequest.MAX_PAGE_SIZE` |
| `PageRequest[T]`, `NewPageRequest`, `Normalize`, `Offset` | `record PageRequest<T>(number, size, sort)`, `PageRequest.of`; siempre normalizada (la normalización la hace el constructor); `offset()` |
| `Page[T]`, `NewPage`, `MapPage` | `record Page<T>(items, total, number, size, totalPages)`, `Page.of`, `page.map(fn)` |
| `ReadRepository`, `WriteRepository`, `Repository` | Las mismas tres interfaces; el contexto es el primer parámetro (C1); `find(ctx, spec)` sin orden equivale al variádico vacío |
| `UnitOfWork.Do` | `UnitOfWork.run(ctx, work)` (`do` es palabra reservada) |
| `Equaler[T]` | Desaparece (C9) |
| `context.Context` (biblioteca estándar) | `Context`, `Context.Key<T>` (C1) |

### 2.3 `domain.spec` (Go `pkg/domain/spec`)

| Go | Java |
|---|---|
| `Expr` (interfaz con método sellado) | `sealed interface Expr` con sus siete `record` |
| `Op` y `Op.String()` | `enum Op`; `text()` y `toString()` dan el texto de Go |
| `Compare`, `AndExpr`, `OrExpr`, `NotExpr`, `Const`, `AnyExpr`, `CustomExpr` | `record` del mismo nombre; las partes ausentes son `Optional` y las listas, copias inmutables |
| `Walk`, `Format` | `Exprs.walk`, `Exprs.format` (divergencia 5) |
| `Specification[T]` (`IsSatisfiedBy`, `Expr`) | `Specification<T>` (`isSatisfiedBy`, `expr()`) |
| `Spec[T]` | `final class Spec<T>` |
| `New` | `Spec.of(expr, predicate)` (`new` es palabra reservada) |
| `All`, `None`, `From`, `Custom` | `Spec.all()`, `Spec.none()`, `Spec.from(s)`, `Spec.custom(name, predicate, args...)` |
| Funciones `And`, `Or`, `Not` | `Spec.allOf(...)`, `Spec.anyOf(...)`, `Spec.not(s)` |
| Métodos `And`, `Or`, `Not` | `and(...)`, `or(...)`, `not()` |
| Valor cero de `Spec` (lo satisface todo) | `Spec.all()` |
| `Comparable`, `Ordered`, `OrderedBy`, `Text`, `Time`, `Optional`, `Collection`, `OptionalTime` | `Fields.comparable`, `ordered`, `orderedBy`, `text`, `time`, `optional`, `collection`, `optionalTime` |
| `Field[T, V]` (`Name`, `Value`, `Eq`, `Ne`, `In`, `NotIn`) | `Field<T, V>` (`name`, `value`, `eq`, `ne`, `in`, `notIn`) |
| `OrderedField` (`Gt`, `Ge`, `Lt`, `Le`, `Between`, `Asc`, `Desc`) | `OrderedField<T, V>`, que extiende `Field` (en Go lo incrusta) |
| `CompareField` | `CompareField<T, V>` (mismos métodos) |
| `TextField` (`Contains`, `StartsWith`, `EndsWith`, `EqualFold`, `ContainsFold`) | `TextField<T>`, que extiende `OrderedField<T, String>` |
| `TimeField` (`Eq`, `After`, `AtOrAfter`, `Before`, `AtOrBefore`, `Between`, `Asc`, `Desc`) | `TimeField<T>` sobre `Instant` |
| `OptionalField` (`IsNull`, `IsNotNull`, `Eq`, `In`); el captador devuelve `*V` | `OptionalField<T, V>`; el captador devuelve `Optional<V>` |
| `CollectionField` (`Any`, `None`, `IsEmpty`) | `CollectionField<T, C>`; `any()`/`none()` sin argumento equivalen a `Any(nil)`/`None(nil)` |
| `OptionalTimeField` (`IsNull`, `IsNotNull`, `After`, `AtOrAfter`, `Before`, `AtOrBefore`) | `OptionalTimeField<T>` |
| `Order[T]`, `Order.Compare`, `CompareAll` | `Order<T>`, `compare(a, b)`, `Order.compareAll(orders, a, b)` |

### 2.4 `domain.vocab` (Go `pkg/domain/vocab`)

Reglas que valen para toda la tabla y no se repiten en cada fila: `NewX`/`MustX` → `X.of` (C6);
`String()` → `toString()`; `MarshalText`/`UnmarshalText` → `toString()` y la fábrica (C8);
`MarshalJSON`/`UnmarshalJSON` (`Money`, `ValidPeriod`) → regla 14 de §1.4;
`IsZero()` desaparece salvo en `Premises` (C4); `Equal` → `equals` (C9).

| Go | Java |
|---|---|
| `Name`, `NewName`, `MustName`, `NameMaxLength`, `EqualFold`, `CapitalizeWords` | `record Name(String value)`, `Name.of`, `Name.MAX_LENGTH`, `equalFold`, `Name.capitalizeWords` |
| `Description`, `DescriptionMaxLength`; `Remark`, `RemarkMaxLength` | `record Description`, `Description.MAX_LENGTH`; `record Remark`, `Remark.MAX_LENGTH` |
| `Tag`, `NewTag` | `record Tag(String value)`, `Tag.of`, `Tag.MAX_LENGTH` |
| `TagSet`, `NewTagSet`, `TagSetOf`, `Tags`, `Len`, `Contains`, `With`, `Without` | `TagSet`, `TagSet.of(labels...)`, `TagSet.ofTags`, `tags()`, `size()`, `contains`, `with`, `without`; el valor cero es `TagSet.EMPTY` |
| `CountryCode`, `Spain` | `record CountryCode`, `CountryCode.SPAIN` |
| `CurrencyCode`, `EUR`, `USD`, `GBP`, `MinorUnits` | `record CurrencyCode`, `CurrencyCode.EUR`/`USD`/`GBP`, `minorUnits()` |
| `LanguageCode` | `record LanguageCode` |
| `RegionCode`, `Country` | `record RegionCode`, `country()` (divergencia 18) |
| `RegulationSource` (struct), `NewRegulationSource`, `AppliesIn`, `AppliesInRegion` | `record RegulationSource`, `RegulationSource.of`, `appliesIn`, `appliesInRegion`; añadido `withDescription` (divergencia 10) |
| `Premises`, `MaxPremisesPiece`, `Normalized(prefix)` | `record Premises`, `Premises.MAX_PIECE`, `normalized(prefix)`; `normalized()` es `Normalized("")`; conserva `isZero()` |
| `Actor`, `SystemActor`, `NewActor`, `IsSystem` | `Actor`, `Actor.SYSTEM`, `Actor.of`, `isSystem()` |
| `FactReference`, `NewFactReference` | `record FactReference(factId, typeCode)`, `FactReference.of`, `FactReference.MAX_TYPE_CODE` |
| `Decimal` (alias de `shopspring/decimal`) | `java.math.BigDecimal` (C13) |
| `ParseDecimal`, `MustDecimal` | `Decimals.parse` |
| `DecimalFromInt` | `BigDecimal.valueOf(long)` |
| `StringMinPlaces` | `Decimals.stringMinPlaces` |
| `CompareDecimal` | `BigDecimal.compareTo` |
| Métodos de `decimal.Decimal` que usa el paquete: `String`, `StringFixed`, `Round`, `Div`, `Equal`, `IntPart` | `Decimals.toPlain`, `toFixed`, `round` (mitad lejos de cero), `divide` (16 decimales, `Decimals.DIVISION_PRECISION`), `equal`, `intPart` |
| `Money`, `NewMoney`, `MustMoney`, `Zero`, `ErrCurrencyMismatch` | `record Money(amount, currency)`, `Money.of(BigDecimal, CurrencyCode)`, `Money.of(String, String)`, `Money.zero`, `Money.CURRENCY_MISMATCH` |
| `Amount`, `Currency`, `IsZeroAmount`, `IsNegative` | `amount()`, `currency()`, `isZeroAmount()`, `isNegative()` |
| `Add`, `Sub`, `Mul`, `Neg`, `Round`, `Cmp`, `Allocate` | `add`, `subtract`, `multiply`, `negate`, `round`, `compare`, `allocate(long...)` |
| `Percentage`, `NewPercentage`, `MustPercentage`, `PercentageFromFraction` | `record Percentage(points)`, `Percentage.of(BigDecimal)`, `Percentage.of(String)`, `Percentage.ofFraction` |
| `Points`, `Fraction`, `Within`, `Of`, `AddTo`, `ChainedDiscount` | `points()`, `fraction()`, `within`, `applyTo`, `addTo`, `Percentage.chainedDiscount` |
| `Date`, `NewDate`, `MustDate`, `ParseDate`, `DateOf`, `Today(loc)` | `record Date(LocalDate value)`, `Date.of(year, month, day)`, `Date.parse`, `Date.of(Instant, ZoneId)`, `Date.today()` / `Date.today(ZoneId)` |
| `Year`, `Month`, `Day`, `BaseDate`, `AddDays`, `AddMonths`, `Weekday`, `DaysUntil`, `Before`, `After` | `year()`, `month()`, `day()`, `baseDate()`, `addDays`, `addMonths`, `weekday()`, `daysUntil` (divergencia 13), `before`, `after` |
| `Time(loc)`, `BaseTime` | `toInstant(ZoneId)`, `toInstant()` |
| `Date.Compare`, `CompareDates` | `compareTo` (`Date` es `Comparable<Date>`) |
| `ValidPeriod`, `NewValidPeriod`, `OpenPeriodFrom`, `OpenPeriodNow`, `PeriodBetweenDates` | `record ValidPeriod(from, Optional to)`, `ValidPeriod.of`, `openFrom`, `openNow`, `betweenDates` |
| `From`, `To`, `IsOpenEnded`, `IsEmpty`, `IsActiveAt`, `IsActive`, `HasExpiredAt`, `HasExpired`, `Duration`, `Overlaps`, `CloseAt` | `from()`, `to()`, `isOpenEnded()`, `isEmpty()`, `isActiveAt`, `isActive()`, `hasExpiredAt`, `hasExpired()`, `duration()` (`Optional<Duration>`), `overlaps`, `closeAt` |
| `CheckDigitKeys`, `ValidCheckDigit` y su retorno `(valid, known)`, `NormalizeDocumentNumber` | `CheckDigits.keys()`, `CheckDigits.check` con `CheckDigits.Result` (`VALID`, `INVALID`, `UNKNOWN_KEY`), `CheckDigits.normalizeDocumentNumber` |
| `DocumentKind` (cadena con seis constantes) | `record DocumentKind(String value)` con seis constantes; conjunto abierto, como en Go |
| `DocumentRule`, `RegisterDocumentRule` | `@FunctionalInterface DocumentRule`, `DocumentRules.register` |
| `Identification`, `NewIdentification` | `record Identification(kind, country, number)`, `Identification.of` |
| `IBAN`, `NewIBAN`, `Country`, `Formatted` | `record IBAN(String value)`, `IBAN.of`, `country()`, `formatted()` |
| `Phone`, `NewPhone`, `NewPhoneWithDefault`, `MustPhone`, `CallingCode`, `NationalNumber`, `Formatted` | `Phone`, `Phone.of(s)`, `Phone.of(s, defaultCallingCode)`, `callingCode()`, `nationalNumber()`, `formatted()` |
| `Email`, `NewEmail`, `MustEmail`, `LocalPart`, `Domain` | `record Email(String value)`, `Email.of`, `Email.MAX_LENGTH`, `localPart()`, `domain()`. **Procedencia:** análisis: porte traducido de `net/mail` y de `net/netip` (direcciones IP) de Go 1.27.0, BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md` |
| `URL`, `NewURL`, `MustURL`, `Parsed()` | `URL`, `URL.of`, `scheme()`, `host()`, `toURI()` (divergencia 3). **Procedencia:** análisis: porte traducido de `net/url` y de `net/netip` (direcciones IP) de Go 1.27.0, BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md` |
| Ayudantes no exportados `invalid`, `quote` | `Vocab.invalid`, `Vocab.quote` (acceso de paquete) |

Clases con acceso de paquete que no corresponden a un símbolo de `vocab`: `MailAddrSpec` (la parte
de `net/mail.ParseAddress` que reconoce una dirección sin nombre), `GoUrl` (`net/url.Parse` y
`URL.String`), `GoNetip` (`netip.ParseAddr`), y los ayudantes de `Vocab` para tratar una cadena
byte a byte como hace Go (`bytes`, `unbytes`) y para clasificar caracteres ASCII (`letters`,
`alnum`, `digits`, `words`).

### 2.5 `domain.traits` (Go `pkg/domain/traits`)

| Go | Java |
|---|---|
| `Named` (`Name`) | `Named` (`name()`) |
| `Describable` (`Description`), `Commentable` (`Remark`) | `Describable` (`Optional<Description> description()`), `Commentable` (`Optional<Remark> remark()`) |
| `Regulated` (`RegulationSource`, `ValidPeriod`), `Temporal` (`ValidPeriod`) | `Regulated`, `Temporal`: `validPeriod()` tiene la misma firma en las dos, así que una clase las implementa con un solo método |
| `Activatable` (`IsActive`), `TestMarked` (`IsTest`), `Snapshotter` (`AuditSnapshot`) | `Activatable` (`isActive()`), `TestMarked` (`isTest()`), `Snapshotter` (`Map<String, Object> auditSnapshot()`) |
| `Activation` (valor cero activo), `RestoredActivation`, `IsActive`, `Activate`, `Deactivate` | `new Activation()`, `Activation.restored`, `isActive()`, `activate()`, `deactivate()` |
| `Validity`, `NewValidity`, `ValidPeriod`, `IsValidAt`, `IsCurrentlyValid`, `HasExpired`, `ExpiresWithin`, `ExpireAt`, `Reopen` | `new Validity(period)`, `validPeriod()`, `isValidAt`, `isCurrentlyValid()`, `hasExpired()`, `expiresWithin`, `expireAt` (devuelve si cambió; lanza `ValidationException`), `reopen()` |
| `TestFlag`, `RestoredTestFlag`, `IsTest`, `MarkAsTest`, `UnmarkAsTest`, `SetTest` | `new TestFlag()`, `TestFlag.restored`, `isTest()`, `markAsTest()`, `unmarkAsTest()`, `setTest` |
| `AuditStamp` (struct; los campos de modificación pueden ser cero) | `record AuditStamp(createdAt, createdBy, Optional modifiedAt, Optional modifiedBy)` |
| `Audited`, `RestoredAudit`, `AuditStamp`, `CreatedAt`, `CreatedBy`, `ModifiedAt`, `ModifiedBy` | `new Audited()`, `Audited.restored`, y los cinco accesores, que devuelven `Optional` (vacío hasta el primer sello) |
| `Auditable` (`AuditStamp` y el método no exportado `stamp`) | `Auditable` (`audited()`, `auditStamp()` por defecto); el sellado se conserva porque `Audited.stamp` tiene acceso de paquete (C12); `audited()` es un añadido (divergencia 10) |
| `Stamp(x, actor, at)` | `Auditable.stamp(x, actor, at)`; `at.UTC()` no aplica a `Instant` (C14) |
| `FieldChange` (`Field`, `Old`, `New`) | `record FieldChange(field, Optional oldValue, Optional newValue)` (`new` es palabra reservada) |
| `Diff` | `FieldChange.diff(before, after)`; los mapas nil de Go son `Map.of()` |
| Ayudante no exportado `equalValue` | `FieldChange.equalValue` (acceso de paquete; divergencia 14) |

En Go un agregado incrusta el rasgo y hereda sus métodos. En Java guarda el componente en un campo
y delega a mano en los métodos de la interfaz de lectura (lo escribirá el generador).

### 2.6 Procedencia de las clases contenedoras y de los métodos que no se llaman como en Go

Cada símbolo Java que no se llama como uno de Go es, o un añadido de la divergencia 10, o lo de
esta tabla.

| Java | A qué corresponde en Go |
|---|---|
| `Fields` (clase contenedora) | Las ocho funciones constructoras de `spec/field.go`: `Comparable`, `Ordered`, `OrderedBy`, `Text`, `Time`, `Optional`, `Collection`, `OptionalTime` |
| `Exprs` | Funciones de paquete `Walk` y `Format` (`spec/expr.go`) |
| `Spec.from`, `Spec.of`, `Spec.allOf`/`anyOf` | `From`, `New`, funciones `And`/`Or` (`spec/spec.go`) |
| `CollectionField.any()`/`none()` sin argumento; `ReadRepository.find(ctx, spec)` | `Any(nil)`/`None(nil)`; el variádico `order...` vacío |
| `Envelopes` | `ClipBytes`, `EnvelopeKey`, `MaxEnvelopeKey` (`envelope.go`) |
| `DomainClock` y `DomainClock.Restore` | `Now`, `SetClock` y la función de restauración que devuelve (`clock.go`) |
| `PageRequest.of`, `Page.of`, `Page.map` | `NewPageRequest`, `NewPage`, `MapPage` (`page.go`) |
| `EventMeta.create()` | `NewEventMeta()` de paquete (`event.go:36-38`). `EventMeta.forAggregate` es añadido (divergencia 10) y `BaseAggregateRoot.newEventMeta()` corresponde al método `NewEventMeta` del agregado (`aggregate.go:65-71`) |
| `UUID.NIL`, `TagSet.EMPTY` | Los valores cero `UUID{}` y `TagSet{}` |
| `Vocab` (acceso de paquete) | Los ayudantes no exportados `invalid` (`vocab/doc.go:23-27`) y `quote` (`vocab/decimal.go:57`) |
| `Decimals` | Funciones de `vocab/decimal.go` y los métodos de `decimal.Decimal` que el paquete usa (`String`, `StringFixed`, `Round`, `Div`, `Equal`, `IntPart`) |
| `CheckDigits` y `CheckDigits.Result` | `CheckDigitKeys`, `ValidCheckDigit` y su retorno doble `(valid, known)`, `NormalizeDocumentNumber` |
| `DocumentRules.register` | `RegisterDocumentRule` y el registro no exportado (`identification.go:33-48`) |
| `Date.today()` / `Date.today(ZoneId)` | `Today(nil)` / `Today(loc)` |
| `Premises.normalized()` | `Normalized("")` |
| `Money.of(String, String)`, `Percentage.of(String)` | `MustMoney`, `MustPercentage` |
| `Activation.restored`, `TestFlag.restored`, `Audited.restored` | `RestoredActivation`, `RestoredTestFlag`, `RestoredAudit` |
| `Context` | `context.Context` (biblioteca estándar de Go; C1) |
| `MailAddrSpec`, `GoUrl`, `GoNetip` (acceso de paquete) | Partes de `net/mail`, `net/url` y `net/netip` de la biblioteca estándar de Go 1.27.0, traducidas (`THIRD-PARTY-NOTICES.md`) |

### 2.7 `domain` e `internal`: lo añadido en la tarea «aplicacion»

| Java | Go |
|---|---|
| `Context.withCancel()`, `withTimeout(Duration)`, `isDone()`, `throwIfDone()`, `remaining()`, `awaitDone(Duration)`, `without(Key)`, `Context.Cancelable` | `context.WithCancel`, `context.WithTimeout`, `ctx.Done()`/`ctx.Err()`, `ctx.Deadline()` (biblioteca estándar; C1, div. 21) |
| `ContextDoneException`, `CanceledException`, `DeadlineExceededException` | `context.Canceled`, `context.DeadlineExceeded` |
| `RawJson` | `json.RawMessage` (C21) |
| `internal.GoJson`, `internal.GoFloat` | `encoding/json.Valid`, `strconv.FormatFloat` (`'g'` y el formato de `encoding/json`), con `json-valid-go.tsv` y `float-g-go.tsv` |

### 2.8 `domain.approval` (Go `pkg/domain/approval`)

| Java | Go |
|---|---|
| `Request.create(...)`, `Request.reconstitute(id, State)` | `New`, `Reconstitute` (C16); `InGroup` → parámetro `Optional<String> group` (C17) |
| `Request.approve/reject/cancel`, `pendingKey()`, `Request.pendingKeyFor`, `GROUP_BLOCK`, `CODE_*` | Los mismos métodos y constantes |
| `RequestID`, `State`, `Status` (`isFinal()`), `Target`, `Action` (`parse`, `segments()` → `Optional`) | `RequestID`, `State`, `Status` (`Final()`; C5), `Target`, `Action` (`Segments()`; div. 38) |
| `Requested`, `Approved`, `Rejected`, `Cancelled` (con `TYPE`), interfaz sellada `Resolution` | Los cuatro eventos; `Resolution` incrustado (div. 38) |
| `PendingException extends ConflictException` | `ErrPending` (forma 4 de §1.1) |

### 2.9 `json` (sin paquete de Go)

`Json.encode`, `decode`, `decodePage`, `fingerprint`, `requireShape` y `JsonCodecException`: la forma Java de `encoding/json` más los `MarshalJSON`/`MarshalText`/etiquetas `json` del dominio. Reglas en §1.4. Con acceso de paquete: `Shapes` (regla 12), `Domain` (regla 14), `Rules`, `Rule`, `Tree`, `Node`.

### 2.10 `time`, `cache`

| Java | Go |
|---|---|
| `time.Clock extends InstantSource` (`now`, `since`, `sleep`) | `time.Clock` |
| `time.fake.FakeClock` (`now`, `since`, `sleep`, `advance`, `set`) | `fake.New`, `FakeClock` |
| `time.real.RealClock` | `real.New`, `RealClock` (div. 42) |
| `cache.Cache` (`get` → `Optional`, `set`, `delete`, `clear`) | `cache.Cache` |
| `cache.memory.MemoryCache` (constructor con y sin `Clock`) | `memory.New`, `NewWithClock` (div. 29) |

### 2.11 `log`, `trace`, `metrics` y sus `vanilla`

| Java | Go |
|---|---|
| `log.Logger` (`debug`, `info`, `warn`, `error`, `with`, `withContext`), `log.Level` (`enum`) | `log.Logger`, `log.Level` |
| `Log.defaultLogger()`, `Log.discard()`, `Log.setDefault` y `Log.Restore`, `SystemLogger` | `log.Default()` (C5), `log.Discard()`, `slog.SetDefault` (div. 31, 32) |
| `log.vanilla.VanillaLogger` (`json`, `text`, `of`, `standard()`, `forService`), `Handler`, `JsonHandler`, `TextHandler`, `Record`, `Attr` | `vanilla.NewJSON`, `NewText`, `New`, `Default()` (C5), `ForService`; los manejadores de `slog` (div. 31) |
| `trace.Tracer` (`start` → `Tracer.Started`; `Tracer.noop()`), `Span` (`spanContext()`), `SpanContext` (ids en hexadecimal; `traceParent()`, `parseTraceParent`), `StartConfig` (`withKind`, `withRemoteParent`, `withNewRoot`), `Kind` | `trace.Tracer`, `Span` (`Context()`), `SpanContext`, `StartOption`/`NewStartConfig` (C17), `Kind`; `OrNoop` desaparece (C19; div. 34) |
| `Traces.contextWithSpan`, `fromContext`, `logAttrs`, `TRACE_PARENT_HEADER` | `ContextWithSpan`, `FromContext`, `LogAttrs`, `TraceParentHeader` (C23) |
| `trace.vanilla.VanillaTracer` (`Options`), `Recorder`, `LogExporter`, `Exporter`, `FinishedSpan` | `vanilla.New`/`Tracer` (C5), `NewRecorder`, `NewLogExporter`, `Exporter`, `FinishedSpan` |
| `metrics.Meter` (`counter`, `histogram`, `gauge` → `Registration`; `Meter.noop()`), `Counter`, `Histogram`, `Metrics` (nombres y etiquetas) | `metrics.Meter`, `Counter`, `Histogram`, las constantes; `OrNoop` desaparece (C19) |
| `metrics.vanilla.Registry` (`counterValue`, `histogramCount`, `gaugeValue`, `seriesLabels`, `handler()`, `writeText`, `registerRuntime`) | `vanilla.NewRegistry` y sus métodos (div. 33) |

### 2.12 `events`, `events.inprocess`, `messaging.inprocess`

| Java | Go |
|---|---|
| `Events.subscribe(dispatcher, type, Class<E>, handler)` → `Subscription`; `Events.WILDCARD` | `events.Subscribe[E]`, `Wildcard` (C18, div. 39) |
| `events.Registry` (`register(type, Class<E>)`, `decode`, `static encode`) | `NewRegistry`, `Register[E]`, `Decode`, `Encode` (div. 23); `TypeOf` desaparece (C18) |
| `events.inprocess.Bus` (`subscribe` → `Subscription`, `publish`) | `inprocess.New`, `Bus` (la función de baja → `Subscription`) |
| `messaging.inprocess.Broker` (`subscribe(consumer, handler, types…)`, `send`), `DeliveryException` | `NewBroker`, `Broker` (C20) |

### 2.13 `application` (raíz), `application.authz`, `application.authorization`

| Java | Go |
|---|---|
| `Handler<I, O>`, `Middleware<I, O>`, `Handler.chain` | `Handler`, `HandlerFunc`, `Middleware`, `Chain` (C11) |
| `Contexts` (`withChannel`, `channel`, `withImportProvenance`, `importProvenance`, `withActor`, `actorFrom`, `withCorrelationId`, `correlationId`, `withCausationId`, `causationId`) | Las funciones de `context.go` (C23, div. 22) |
| `Channel`, `ImportProvenance`, `AuditOperation`, `AuditRecord`, `AuditLog` | `Channel*`, `ImportProvenance`, `Audit*`, `AuditRecord`, `AuditLog` |
| `Publisher`, `EventHandler`, `Dispatcher` (`WILDCARD_EVENT_TYPE`), `Subscription`, `EventRecorder`, `EventDecoder` | Los puertos de `ports.go` (la función de baja → `Subscription`) |
| `OutboxMessage`, `OutboxStore`, `IdempotencyStore`, `IdempotencyEntry`, `IdempotencyLedger`, `IdempotencyKeyed`, `InboxStore`, `Validatable` | Los mismos |
| `IntegrationEvent`, `Envelope`, `Translator`, `MessageSender`, `MessageHandler` | Los mismos (div. 41) |
| `MigrationState`, `MigrationStatus`, `SchemaMigrator`, `SchemaOutdatedException`, `SchemaDirtyException`, `Module`, `Starter`, `Stopper`, `Mapper` | Los mismos (`ErrSchema*` → excepciones) |
| `Outcomes` (`OK`…`ERROR`, `of`), `Ids.parse`, `Merged`, `MergedParties`, `CompanyToday` | `Outcome*`, `ParseIDs` (div. 45), `merged.go`, `today.go` |
| `authz.AuthorizationContext` (`builder`), `Permission` (`of`, `parse`, `wellFormed`, `WILDCARD`), `Principal`, `Request`, `Resolution`, `Outcome`, `ActorKind`, `AccessLevel`, `Grant`, `Subject`, `ServicePrincipal`, `Authenticator`, `Resolver`, `Directory` | `authz.Context` (C5, div. 35), `PermissionOf`, `MustPermission`, el resto con el mismo nombre |
| `authz.Authz` (`withContext`, `fromContext`, `require`, `requireWrite`, `scopeSpec`, `policyVersion`, `servicePrincipalContext`) | Las funciones de `authz` (C23) |
| `NoCredentialsException`, `InvalidCredentialsException`, `IndeterminateException` | `ErrNoCredentials`, `ErrInvalidCredentials`, `ErrIndeterminate` |
| `authorization.DirectoryResolver` (`Options`), `MemoryDirectory`, `Authenticators.of` | `authorization.Resolver` (C5), `NewMemoryDirectory`, `Authenticators` |

### 2.14 `application.outbox`, `.orchestration`, `.messaging`, `.hosting`, `.approval`, `.pipeline`

| Java | Go |
|---|---|
| `outbox.Recorder`, `Recorders.of` | `NewRecorder`, `Recorders` (C20: el primer fallo se relanza sin prefijo) |
| `outbox.Relay.of`, `Relay.forwarder`, `Relay.Options` (`withBatchSize`, `withMaxAttempts`, `withLogger`, `withName`, `withTelemetry`), `relayOnce`, `run`, `Deliver` | `NewRelay`, `NewForwarder`, `RelayOption` (C17), `RelayOnce` (div. 27), `Run` (div. 28), `DeliverFunc` |
| `orchestration.Orchestrator.of(repo, uow, Options)`, `repository`, `create`, `update`, `delete(ctx, id)` y `delete(ctx, id, fn)`, `execute` | `New`, `WithOutbox`/`WithPublisher`/`WithAuditLog` (C17), `Execute` como método (div. 39) |
| `EventsNotPublishedException` | `ErrEventsNotPublished` (C20, div. 26) |
| `messaging.Messaging` (`validType`, `envelope`, `relay`, `lag`, `OUTCOME_DUPLICATE`, `OUTCOME_IGNORED`) | `ValidType`, `Envelope`, `NewRelay`, `Lag`, `Outcome*`; `TypeOf` desaparece (C18) |
| `messaging.Recorder` (`use`, `on(type, Class<E>, fn)`) | `NewRecorder`, `Use`, `On[E]` (div. 30) |
| `messaging.Consumer` (`handle(type, Class<E>, handler)`, `types`, `withTelemetry`, `handleMessage`), `Consumer.Handler` | `NewConsumer`, `Handle[E]`, `Types`, `WithTelemetry`, `HandleMessage` (div. 37) |
| `hosting.Host.of(List<Module>)`, `modules`, `start`, `stop`, `ModuleException` | `NewHost` (div. 40), `Modules`, `Start`, `Stop` (C20) |
| `approval.Policy` (`never()`, `fixed(Set)`), `Approvals.approvePermission`, `Approvals.PENDING_KEY_FIELD`, `RequestInput`, `Service` | `Policy`, `Never`, `Fixed` (div. 38), `ApprovePermission`, `PendingKeyField`, `RequestInput`, `Service`; el alias `Repository` desaparece (div. 39) |
| `pipeline.Pipeline` (`validating`, `transactional`, `retryOnConflict`, `logging`, `observed(Class<I>, …)`, `requirePermission`, `idempotent(Class<O>, …)`, `FIELD_REQUEST`, `FIELD_OUTCOME`, `CODE_IDEMPOTENCY_KEY_REUSED`) | `Validating` (div. 36), `Transactional`, `RetryOnConflict`, `Logging`, `Observed` (C3), `RequirePermission`, `Idempotent` (div. 25), las constantes |

## 3. Divergencias

Todas por la misma razón admitida: reproducir a Go añadiría complejidad innecesaria. «Reproducido»
dice si el comportamiento de Go se conserva.

| N.º | Divergencia | Por qué | ¿Reproducido? |
|---|---|---|---|
| 1 | **Más estricto.** (a) Los `record` validan en su constructor (`Identification`, `FactReference`, `RegulationSource`, `ValidPeriod`); `PageRequest` siempre está normalizada; `Regulated` exige origen y periodo. (b) Un `null` donde Go tolera nil (`Raise(nil)`, `Walk(nil)`, `Format(nil)`, especificación nil, `SetClock(nil)`) lanza `NullPointerException`. (c) Regla general: todo `record` y toda clase rechaza componentes y elementos de lista `null`, y los literales de struct de Go admiten cualquier combinación de campos; alcanza a `AndExpr`, `OrExpr`, `NotExpr`, `AnyExpr`, `CustomExpr`, `EventMeta`, `AuditStamp`, `FieldChange` y `FieldError`, cuyas partes ausentes son `Optional` vacío, no `null`. (d) Casos con regla propia: `Compare` exige valor vacío si y sólo si el operador es `IS_NULL`/`IS_NOT_NULL`, y una colección si es `IN`/`NOT_IN` (`IllegalArgumentException`); `ValidationException(List)` rechaza la lista vacía (`IllegalArgumentException`; véase 17); `RegulationSource` con un `Optional` `null` lanza `NullPointerException` | Java no tiene literales de struct ni valores cero; tolerar `null` contradice C4; un `Compare` incoherente no lo construye ninguna función de `spec/field.go` y sólo podría romper a un traductor | No (más estricto) |
| 2 | `errors.Is` a través de `errors.Join` y de envolturas: sin equivalente; las excepciones de dominio no se envuelven | Un ayudante que recorra causas y suprimidas invitaría a envolver | No |
| 3 | `URL.Parsed()` queda en `scheme()`, `host()` y `toURI()`. `host()` es el de Go sin escapar; si lleva bytes que no forman UTF-8 (`http://x%80.com/`), cada uno se ve como U+FFFD, porque un `String` de Java no puede llevarlos. `toURI()` está vacío cuando `java.net.URI` no admite lo que Go sí | Exponer todo `url.URL` es portar su API entera sin usuario | En parte |
| 4 | `spec`: `NaN` y cero negativo se comparan como en `Double.equals`/`compare`, no como en Go; `Fields.ordered` sobre `String` ordena por UTF-16 (`Fields.text` sí ordena como Go); `OrderedField` admite cualquier `Comparable` | Reproducirlo pide tratar cada tipo numérico aparte; los almacenes SQL tampoco coinciden entre sí | No |
| 5 | `Exprs.format` escribe los valores con formato propio, no con `%#v` | Es sintaxis de Go; su uso son trazas y mensajes | No |
| 6 | Mensajes: `GoText.quote` no escapa los no imprimibles fuera de ASCII como `%q`; donde Go escribe `%T` sale el nombre de clase Java. `UUID.parse` mide y corta en bytes de UTF-8 como Go, también con entradas que no son ASCII, y cita la misma cadena que Go (sin guiones si ya los había quitado); el texto citado sólo puede diferir por lo dicho de `%q`. Eso vale para el texto bien formado: el que lleva un sustituto suelto no tiene bytes de UTF-8 que cortar y va en la divergencia 20 | Tabla de imprimibles de Go; los nombres de tipo difieren por definición | No |
| 7 | **Unicode 17 frente a Unicode 16.** Go 1.27.0 usa Unicode 17.0.0 y el JDK 25, Unicode 16. `GoText.equalFold` coincide con `strings.EqualFold` en todo Unicode 16. No reproducido, sólo lo añadido en Unicode 17: 28 pares de caja que Go convierte y pliega y Java no (U+A7CE/U+A7CF, U+A7D2/U+A7D3, U+A7D4/U+A7D5 y U+16EA0–U+16EB8 con U+16EBB–U+16ED3), que afectan a `equalFold`, `toUpper` y `toLower`; y 4.644 puntos que Go clasifica como letra y Java no, más 10 dígitos (U+11DE0–U+11DE9), que afectan a `Tag`. `isSpace` e `isControl` coinciden en todos los puntos | El JDK 25 no trae las tablas de Unicode 17; incluirlas a mano sería mantenerlas en el framework. Desaparece sola cuando el JDK de referencia pase a Unicode 17 | No, en lo añadido por Unicode 17 |
| 8 | `Date`: años fuera de 0..9999 y medianoches que no existen por cambio de hora no se garantizan iguales | Go mismo no garantiza cuál de las dos horas devuelve | No garantizado |
| 9 | Correo y URL: está garantizado lo que recorren las tablas generadas con Go (§4.2). Todas las filas se reproducen: no hubo que sacar ninguna. De las tablas de `net/url` se omiten al generarlas las entradas con bytes que no forman UTF-8, que un `String` de Java no puede representar. No se portan, porque `Email` nunca los acepta (Go devuelve una dirección distinta de la entrada): la parte local entre comillas, la forma `nombre <dirección>`, los grupos y los comentarios | Portar esos caminos sería traducir código cuyo resultado se descarta siempre | Sí, en lo que cubren las tablas |
| 10 | Añadidos sin equivalente en Go: `Validation.attempt`, `Validation.throwIfInvalid`, `UuidIdentifier`/`LongIdentifier`, `EventMeta.forAggregate`, `RegulationSource.withDescription`, `Auditable.audited()`, el paquete `internal`. Las clases contenedoras y los métodos renombrados de §2.6 no son añadidos | Son la forma Java de algo que en Go hace el lenguaje (retorno de error, incrustación, literal de struct) | — |
| 11 | **Excepción a C3:** `BaseEntity`/`BaseAggregateRoot` no reciben `Class<ID>`; el mensaje de identidad nula toma la clase del id recibido y, si el id es `null`, dice `identifier must not be zero` (Go escribe siempre el tipo, `entity.go:34-35`) | Pedir la clase en cada constructor sólo para un mensaje de error es complejidad innecesaria | En parte |
| 12 | `Envelopes.clipBytes` con `n < 0` lanza `IllegalArgumentException`; Go entra en pánico por índice fuera de rango (`envelope.go:10-17`) | Mismo significado (error de programación), con la excepción idiomática | En lo esencial |
| 13 | `Date.daysUntil` y `ValidPeriod.duration()` devuelven el valor real; Go pasa por `time.Duration`, que satura en unos 292 años (`date.go:103-105` da como mucho 106751 días; `period.go:102-107`) | Reproducir la saturación sería portar un límite de representación de Go | No (Java da el valor correcto) |
| 14 | `equalValue` de `FieldChange.diff`: Go usa el método `Equal` por reflexión, luego `==` y, para lo no comparable, el texto de `fmt.Sprint` (`traits/helpers.go:12-27`); Java usa `compareTo` para dos `BigDecimal` y `Objects.deepEquals` para el resto. Difiere con valores no comparables de distinto tipo e igual texto (`[]int{1}` y `[]string{"1"}` son iguales en Go; `List.of(1)` y `List.of("1")` no lo son en Java), con colecciones que contengan decimales de distinta escala (`compareTo` sólo se aplica al valor suelto) y con tipos propios cuyo `Equal` difiera de su `equals` | El último recurso de Go depende del formato de `fmt`; `toString()` de Java no es equivalente. Los tipos del framework cumplen C9, así que el caso normal coincide | En el caso normal |
| 15 | `raise` y `newEventMeta` son `protected`; en Go `Raise` y `NewEventMeta` son exportados. Además, los métodos de `BaseAggregateRoot` son `final` | Go no tiene `protected` y necesita exportarlos para que un agregado de otro paquete los alcance por incrustación; siempre los llama el propio agregado. Que sean `final` protege la versión y los eventos pendientes, que en Go nadie puede sustituir | No (más estricto) |
| 16 | `ValidPeriod` acepta `from` = 0001-01-01T00:00Z; Go lo rechaza con `from/required` porque es el valor cero de `time.Time` (`period.go:31`) | En Java la ausencia es `null` (C4), que sí da `from/required`; ese `Instant` es un valor como otro | No |
| 17 | Una `ValidationException` sin errores de campo se trata en `Validation.merge` y en `validateAll` como «otro error». Coincide con Go para `fmt.Errorf("%w…", ErrValidation)`; difiere sólo para un `&ValidationError{}` vacío, que Go aplanaría a nada. El constructor con datos rechaza la lista vacía: el equivalente del literal vacío es el constructor sin argumentos | Java no distingue las dos cosas con una sola clase por categoría; en la referencia el `ValidationError` vacío sólo lo construye una prueba | En parte |
| 18 | `RegionCode.country()` devuelve un `CountryCode` validado y normalizado. `NewRegionCode` valida el país con `NewCountryCode`, que recorta espacios (`country.go:29`), pero guarda el código sin recortar (`regulation.go:13-22`), y `Country()` devuelve los caracteres anteriores al guion tal cual, sin pasar por el constructor (`regulation.go:35-38`). Para una región con un espacio antes del guion, como `"ES -MD"`, que las dos implementaciones aceptan y guardan igual, hay tres resultados distintos: (a) `country()`: Go da `"ES "`, que no iguala a ningún país, y Java `"ES"`; (b) `RegulationSource` con países `[ES]` y esa región: Go lo rechaza con `regions/scope` y Java lo acepta; (c) `appliesInRegion` de un origen con países `[ES]` y sin regiones: Go da falso y Java verdadero. Lo fija `RegulationTest#regionWithSpaceBeforeTheDashBelongsToItsCountry`. Común a las dos: `"ES -MD"` y `"ES-MD"` son regiones distintas | En Java no se puede construir un `CountryCode` sin validar (C4, C6). Es un defecto de Go (su documentación dice que la parte del país debe ser un `CountryCode` válido); rechazar la entrada sería lo limpio, pero cambia las entradas aceptadas y eso le toca primero a Go (`BACKLOG.md`) | No |
| 19 | `URL.of` rechaza con `url/format` una URL cuya forma escrita no se puede volver a analizar. El único caso conocido es un literal IPv6 cuya zona lleva algo que no es ASCII, como `http://[fe80::1%25ñ]/`: `net/url` lo analiza, `String()` escribe la zona como `%25%C3%B1` y esa cadena ya no se analiza (`url-raw-go.tsv` tiene las dos filas). `NewURL` guarda lo escrito sin volver a analizarlo y `Parsed()` descarta el error de `url.Parse` (`url.go:39-41`): Go acepta la entrada y devuelve `http://[fe80::1%25%C3%B1]/` con `Parsed()` nil (ejecutado con Go 1.27.0). Lo fija `URLTest#ipv6ZoneThatCannotBeReadBackIsRejected`; por eso `url-go.tsv` no lleva ninguna fila con zona no ASCII | Una `URL` de Java siempre tiene `scheme()` y `host()` (C4): no hay forma de construir la de Go sin inventar el host. Es un defecto de Go: su valor no cumple su propio invariante (una URL absoluta analizable). Propuesto a `karpo-fw-go` en `BACKLOG.md` | No (más estricto) |
| 20 | **UTF-16 mal formado.** Un `String` de Java puede llevar un sustituto suelto (U+D800–U+DFFF sin su pareja), que no tiene UTF-8; un `string` de Go no tiene equivalente exacto, y lo más parecido son bytes que no son UTF-8 (`"\xed\xa0\x80"`). `GoText.isWellFormed` lo detecta. El dominio hace una de tres cosas, y ninguna otra (barrido de 4.503 entradas sobre todas las fábricas de texto y las funciones públicas que reciben un `String`, fuera del repositorio; nunca sale una excepción del JDK ni un mensaje con un `?` que no se envió). **(a) Rechazado, citando lo recibido.** `Email.of` (`email/format`; es el «invalid utf-8 in address» de `consumeAtom` de `net/mail`, que aquí se comprueba una vez sobre la cadena entera: Go 1.27.0 rechaza igual `NewEmail("a\xed\xa0\x80@x.com")`), `URL.of` (`url/format`) y `UUID.parse` (`malformed uuid`, con lo recibido sin llaves y con sus guiones, no la cadena cortada que cita Go para bytes no válidos). También, sin código propio porque su alfabeto es cerrado: `IBAN`, `Identification`, `CheckDigits.check` (da `INVALID`), `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode`, `Phone`, `Date`, `Decimals.parse`, `Percentage`, `Money`, `Tag` y `TagSet`. En los tres primeros de esta lista la vista por bytes (`Vocab.bytes`) ve el sustituto como `?`, que nunca es letra ni dígito. **(b) Pasa tal cual.** El texto libre no mira la codificación: `Name`, `Name.capitalizeWords`, `Description`, `Remark`, `Actor.of`, `FactReference.of`, `Envelopes.clipBytes`, `Envelopes.envelopeKey` cuando la identidad cabe y los operadores de `spec.TextField`, igual que Go acepta `NewName("Ana\xed\xa0\x80")` (ejecutado). El sustituto se conserva y las medidas lo cuentan como un punto de código y 3 bytes (`GoText.runeCount`, `GoText.utf8Length`); las comparaciones lo tratan por su valor. **(c) Transformado, sólo en la huella de `Envelopes.envelopeKey`.** Para una identidad de más de 64 bytes, la huella SHA-256 se calcula sobre el UTF-8, donde todo sustituto suelto es `?`: dos identidades mal formadas que sólo difieran en el sustituto dan la misma clave, la misma que da un `?` literal en ese sitio. Go distingue los bytes. Lo fijan `GoTextTest#isWellFormedRejectsLoneSurrogates`, `EmailTest#malformedUtf16IsNotAnAddress`, `URLTest#malformedUtf16IsRejectedInsteadOfBecomingAQuestionMark`, `UUIDTest#parseRejectsMalformedUtf16QuotingWhatItReceived`, `IBANTest#malformedUtf16IsNeverALetterOrADigit`, `IdentificationTest#malformedUtf16IsNeverALetterOrADigit`, `CheckDigitsTest#malformedUtf16NeverValidates`, `TextTest#malformedUtf16PassesThroughFreeText`, `EnvelopesTest#malformedUtf16PassesThroughWhenItFits` y `EnvelopesTest#theFingerprintOfMalformedUtf16TreatsEveryLoneSurrogateAsAQuestionMark` | Go no puede recibir esta entrada. En `URL` es más estricto que el análogo de Go, que escapa los bytes no válidos de la ruta (`http://x.com/a%ED%A0%80b`): un sustituto suelto no tiene bytes que escapar, y dejarlo pasar lo convertía en `?`, el delimitador de la consulta (`http://good.com\uD800.evil.com/` daba el host `good.com`); es el mismo criterio de la divergencia 19. En `envelopeKey`, distinguir los sustitutos pediría una codificación propia para la huella; quien controla la identidad ya puede repetirla entera, así que la colisión no le da nada nuevo. Queda fijado con prueba y anotado en `BACKLOG.md` | No tiene equivalente exacto |
| 21 | Cancelación en forma mínima: no hay canal `Done()`; se espera con `awaitDone`; el plazo se mide con `System.nanoTime()`; `Cancelable` es `AutoCloseable` | Java no tiene `select` sobre canales; un canal propio más un hilo temporizador sería una pieza de concurrencia más para lo que el alcance sólo usa en cuatro sitios | En lo que usa el alcance |
| 22 | `withCorrelationId(ctx, "")` deja el valor ausente (`Context.without`) en vez de guardar la cadena vacía | C4 ya fija que `""` es ausencia; guardar un `Optional` vacío como valor obligaría a cada lector a distinguir «no está» de «está vacío» | Sí: no devuelve nada y tapa la del padre |
| 23 | Tipo de evento explícito (C18, decisión de Javier). `Registry.decode` comprueba además que el evento decodificado declara el nombre pedido (`IllegalStateException`) | Go saca el nombre de un valor cero del tipo; en Java haría falta reflexión sobre constructores. La comprobación extra detecta un registro mal emparejado, que en Go no puede ocurrir. C# no sirve de modelo: nombra por la clase y su `EventType` no admite el punto | Más estricto |
| 24 | **JSON por árbol y códec cerrado.** (i) Orden de claves alfabético; `RawJson` se reescribe compacto; los prefijos de los errores de códec no se reproducen: sale `JsonCodecException` con la de Jackson como causa. (ii) **Sólo tiene forma JSON lo que tiene regla** (regla 12); todo lo demás lanza `JsonCodecException` al escribir y al leer, nunca sale con otra forma. Tienen regla **todos** los tipos de `domain`, `domain.vocab` y `domain.traits` con forma JSON en Go (regla 14) y los eventos de `domain.approval`. Lanzan lo que en Go no es contrato de cable —`Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`, `PageRequest`, las especificaciones y expresiones de `spec`, los agregados, `approval.State`, `Action.Segments`— y los tipos del JDK fuera de la lista (`Duration`, `LocalDate`, `byte[]`, `Set`…). También lanza un valor dinámico sin regla dentro de un `FieldChange` (Go escribiría cualquier cosa). `OutboxMessage`, `IdempotencyEntry`, `Principal`, `Subject` y `ServicePrincipal` no llevan etiquetas `json` en Go ni los serializa ninguna prueba: caen en la regla genérica de los `record` de fuera del dominio | (i) Reproducir bytes exactos exige reimplementar el escritor de `encoding/json`. (ii) La forma por defecto de Jackson para un tipo sin regla sería un documento distinto del de Go, en silencio; lanzar cuesta una comprobación por tipo | En parte |
| 25 | Idempotencia: la clave lleva el nombre de clase Java (divergencia 6) y la huella es el SHA-256 del JSON canónico de Java. **Un almacén de idempotencia no se comparte entre un servicio Go y uno Java.** `Pipeline.idempotent` recibe `Class<Out>` (C3) y el resultado tiene que ser un tipo no genérico con forma JSON | Igualar la huella exige igualar los bytes de `json.Marshal` (ver 24) y el `%T` de Go no existe en Java; la huella sólo se compara consigo misma dentro de un servicio | No |
| 26 | C20: `Outcomes.of` de `EventsNotPublishedException`, `DeliveryException` o `ModuleException` es `error` aunque la causa sea de la taxonomía (en Go `errors.Is` la atraviesa y da el desenlace de la causa). Se pierden los textos `recording events:`, `recording audit:`, `messaging: translating %s:`, `merged parties:` | Añadir un prefijo en Java es envolver, y envolver cambia el tipo que el llamador captura (§1.1). En las tres fronteras la orden ya se confirmó o el fallo es de otro: contar como «conflicto» un fallo de publicación posterior al commit es engañoso, y recorrer causas en `Outcomes.of` lo haría. C# clasifica igual, por el tipo exterior. **Se propone a `karpo-fw-go`** (`BACKLOG.md`) | No |
| 27 | `Relay.relayOnce` devuelve el recuento; si falla el marcado en el almacén, lanza y el recuento no viaja con el fallo | Java no devuelve valor y error a la vez (C10); una excepción con el recuento dentro sería un tipo nuevo para un dato que sólo usa `run`, que ante un fallo corta la tanda igual | En parte |
| 28 | `Relay.run` **vuelve con normalidad** cuando el contexto termina o el hilo es interrumpido (Go sólo sale devolviendo `ctx.Err()`), y espera `interval` completo tras cada tanda (Go usa un `Ticker`, de periodo fijo) | Un método cuya única salida es lanzar obliga a cada llamador a capturar y descartar una parada pedida; un temporizador de periodo fijo pide un hilo o un planificador para algo que no observa ninguna prueba ni llamador de la referencia | No |
| 29 | `MemoryCache.get` borra el caducado sólo si sigue siendo la misma entrada | `ConcurrentHashMap.remove(k, v)` cierra la ventana sin coste; reproducirla sería portar un defecto | No (corrige) |
| 30 | `messaging.Recorder.record` llama a los traductores y al almacén sin cerrojo | Una lista de copia en escritura da la misma instantánea sin retener un cerrojo durante código ajeno (C24); mantenerlo permitiría un bloqueo que Go también tiene | Más permisivo |
| 31 | `log/vanilla` sin `slog`: `Handler`, `Record` y `Attr` propios; `Slog()` desaparece (lo cubre `Log.setDefault`); la hora se escribe en UTC; una clave repetida entre `with`, la llamada y el contexto sale una vez y gana la explícita (en Go, la de `With` saldría dos veces); `Level` es un `enum`; los fallos de escritura se descartan | El JDK no tiene `slog`; portarlo entero (grupos, `LogValuer`, `ReplaceAttr`) es una biblioteca aparte que el alcance no usa. La clave duplicada produce JSON con claves repetidas, que ninguna prueba pide | En lo que comparan las pruebas |
| 32 | `Log.defaultLogger()` escribe por defecto en `System.getLogger("karpo")` | `slog.Default()` no existe; `System.Logger` es el registrador del JDK que cualquier aplicación ya puede redirigir sin dependencia | No |
| 33 | `metrics/vanilla`: `registerRuntime` publica `jvm.threads`, `jvm.memory.heap`, `jvm.gc.cycles` en vez de `go.*`; `handler()` devuelve `com.sun.net.httpserver.HttpHandler`; reusar un nombre con otro tipo de instrumento lanza `IllegalStateException` | No hay goroutines en la JVM y publicar hilos con el nombre `go.goroutines` engañaría; `http.Handler` no existe y el servidor decidido es el del JDK; el pánico de Go es una excepción no comprobada | En parte |
| 34 | `trace`: `SpanContext` guarda los ids como texto hexadecimal; `Tracer.start` devuelve `Started(context, span)`; `Span.Context()` → `spanContext()` | Un `byte[]` en un `record` rompe igualdad e inmutabilidad (C21) y los ids sólo se usan como texto; Java no devuelve dos valores; `context()` chocaría con el contexto de dominio que el mismo código maneja | Sí en lo observable |
| 35 | `authz`: el tipo se llama `AuthorizationContext` (C5) y no se puede construir ni deserializar sin validar; `MustPermission` → `Permission.parse`, que lanza `IllegalArgumentException` | El nombre es el de C# y el del comentario de Go, y evita el choque con `domain.Context` (propuesto a `karpo-fw-go`). Go admite el literal sin validar porque no puede impedirlo; permitirlo en Java obligaría a cada consumidor a comprobar las invariantes que `NewContext` garantiza. El pánico de un `Must` es una excepción no comprobada (C6) | Más estricto |
| 36 | `Pipeline.validating` convierte en `ValidationException` sólo una `DomainException` que no sea de validación; cualquier otra excepción sigue su curso | En Go `Validate()` devuelve errores y un pánico pasa de largo; en Java las dos cosas son excepciones y convertir todas taparía fallos de programación | En parte |
| 37 | `Consumer.handleMessage` cierra el span, cuenta y relanza cualquier excepción por el mismo camino | Java no distingue pánico de error; dos caminos harían lo mismo | Sí en lo observable |
| 38 | `domain.approval`: `Resolution` es una interfaz sellada y `Approved`, `Rejected`, `Cancelled` son `record` planos; `Policy.fixed` recibe un `Set<Action>`; `Action.segments()` devuelve `Optional` | Un `record` no puede incrustar otro: componerlo exigiría un segundo aplanado en el códec; el mapa de Go a `struct{}` es un conjunto; tres cadenas vacías como «no tiene» es C4 | Sí en JSON y semántica |
| 39 | Desaparecen: alias `CommandHandler`, `QueryHandler`, `events.Event`, `events.Wildcard`, `approval.Repository`; `Execute` es método de `Orchestrator` | Java no tiene alias de tipo ni de constante (queda `Dispatcher.WILDCARD_EVENT_TYPE`) y sí métodos genéricos | — |
| 40 | `Host.of` lanza `IllegalArgumentException` con el mismo texto para módulo duplicado, dependencia desconocida y ciclo | Son errores de configuración sin centinela en Go; una clase por caso no daría a nadie nada que capturar distinto | Sí |
| 41 | `Envelope.id` y `Envelope.subject` son `Optional<String>` en memoria; **en el cable se escriben siempre**, `""` si faltan, y `""` se lee como ausente | C4 para el tipo; Go no pone `omitempty` en esas dos claves (`integration.go:31-34`) y un consumidor Go espera encontrarlas | Sí |
| 42 | `RealClock.sleep` interrumpido restaura la marca de interrupción y vuelve | `time.Sleep` no se puede interrumpir; una `InterruptedException` comprobada en la interfaz `Clock` contaminaría a todos sus usuarios | — |
| 43 | Añadidos sin equivalente en Go (se suman a la divergencia 10): paquete `json`, `RawJson`, `GoJson`, `GoFloat`, `Context.Cancelable`, `Tracer.Started`, `Subscription`, `Meter.Registration`, `Resolution.orThrow`, `Log.setDefault` y `Log.Restore`, `MemoryDirectory.recover`, `Json.requireShape`, **`Json.decodePage`**, `MigrationState` | Cada uno sustituye a algo que Go resuelve con la biblioteca estándar, un retorno doble, una función devuelta, un tipo genérico reificado (`json.Unmarshal` en un `Page[T]`) o una cadena con constantes | — |
| 44 | `application` y `application.authz` importan las **anotaciones** de Jackson (`com.fasterxml.jackson.annotation`); en Go el paquete de contratos sólo usa la biblioteca estándar (`archtest`, regla 2) | Las etiquetas `json:"…"` de Go son parte de la biblioteca estándar; su equivalente declarativo en Java son anotaciones. La alternativa es un registro central en `json` que conozca cada tipo de aplicación: más piezas para lo mismo. No entra `databind` ni comportamiento | — |
| 45 | `Ids.parse` exige `T extends Identifier` (Go, `T comparable`) y cuenta como «no se interpreta» sólo `DomainException` e `IllegalArgumentException` del analizador | Java no tiene valor cero de un tipo genérico: `Identifier.isZero()` es la forma existente de preguntarlo. Un error devuelto en Go es en Java una excepción de entrada inválida; cualquier otra es un fallo de programación y sigue su curso | Sí para identificadores |
| 46 | **Una propiedad obligatoria ausente hace fallar la lectura** (`JsonCodecException`); Go deja el valor cero. Consecuencia: un consumidor Java de un productor Go, o de un Java más antiguo, que no envíe un campo obligatorio falla al leer el mensaje. **Añadir un campo a un evento exige declararlo `Optional` o desplegar antes el productor.** No afecta a quitar campos (regla 10) ni a las claves que en Go llevan `omitempty`/`omitzero` (regla 4). Dentro de esta divergencia: (a) `encoding/json` empareja las claves sin distinguir mayúsculas al leer y el códec de Java sí las distingue: una clave con otra caja cuenta como ausente; (b) un `LanguageCode` obligatorio nunca se puede leer, porque Go lo escribe `{}` y Java no tiene `LanguageCode` cero (regla 14) | Un `record` no tiene valor cero silencioso, e inventarlo (`""`, `0`, `null`) rompe las invariantes de los constructores, que rechazan `null` y validan; hacer opcional cada componente para imitarlo desharía C4 | No (más estricto) |
| 47 | `BigDecimal` en JSON (regla 13): se lee con `Decimals.parse`, que **rechaza el exponente**; shopspring lo admite al leer (ejecutado). Al escribir, el texto es `Decimals.toPlain` (sin ceros finales, como Go: `"12.5"`): tras una ida y vuelta la igualdad es `Decimals.equal`, no `equals` | El porqué ya está en la referencia (`vocab/decimal.go:14-16`: `1e100000000` cabe en una petición y obliga a construir un entero de cien millones de cifras); un segundo analizador sólo para JSON sería una pieza más y una puerta a ese ataque. La escala no es contrato (C13) | Más estricto |
| 48 | Un `enum` con texto declarado (`MigrationState`, `ActorKind`, `authz.Outcome`, `approval.Status`, **`Channel`, `AuditOperation`**) **rechaza al leer un texto desconocido**; en Go son `string` y lo admitirían. `AccessLevel` no: su `parse` nunca falla (lo desconocido es `RESTRICTED`), como en Go. `DocumentKind` tampoco: es un conjunto abierto en las dos | Admitir un texto desconocido en un `enum` exige un valor «otro» en cada uno, que ningún código del alcance sabría tratar | Más estricto |
| 49 | **La lectura de un tipo del dominio pasa por su constructor o su fábrica: revalida y normaliza.** En Go sólo revalidan `Money`, `ValidPeriod` y los tipos de texto; `Actor`, `FactReference`, `Identification`, `RegulationSource`, `AuditStamp` y `FieldError` son structs que se leen sin validar (ejecutado: un `Identification` con número inválido y un `Actor` con espacios en el nombre se leen tal cual). En Java: el contenido inválido es `JsonCodecException` con la excepción de dominio como causa; el nombre de un `Actor` se recorta y el código de un `FactReference` pasa a mayúsculas; **un actor sin party cuyo nombre no sea `System` no se puede leer** (Go lo deja como actor de sistema con ese nombre) | En Java estos tipos no se pueden construir sin validar (C4, C6, divergencia 1) y `Actor` tiene constructor privado: saltárselo exigiría puertas traseras en el dominio sólo para el códec. Un documento escrito por las fábricas de Go o de Java siempre se lee | No (más estricto) |
| 50 | **Un `Error` del manejador o de la entrega cuenta como desenlace `error`.** `Pipeline.observed` y `Relay.deliver` capturan `RuntimeException \| Error`: el span registra el fallo, `karpo.usecase.duration` y `karpo.outbox.relayed` llevan `outcome=error` y el `Error` se propaga. En Go un pánico atraviesa el `defer` sin fijar desenlace y no se registra nada | Un `Error` (`AssertionError`, `StackOverflowError`…) es un fallo; contarlo como `ok` mentiría en las métricas. Así lo hace también `Consumer.handleMessage`. Pruebas: `PipelineEdgesTest#observedCountsAnErrorAsAnError` y `RelayTest#anErrorFromDeliveryIsCountedAsAnError` | No (más informativo) |
| 51 | **`DirectoryResolver.resolve` no tiene la rama `invalid-snapshot`.** Go (`authorization/resolver.go:70-71`) devuelve `Undetermined("invalid-snapshot")` si `NewContext` falla | En Java es inalcanzable: `resolve` sólo llega ahí con un principal completo (sujeto no cero, nombre no vacío y party no cero, `Principal.complete`), que es lo que valida `AuthorizationContext.Builder.build`, y las organizaciones efectivas salen de las propias concesiones, así que siempre son un subconjunto. Una rama que no se puede ejercitar no se mantiene; si algún día se alcanzase, la `ValidationException` saldría tal cual | Sí, en todo lo observable |

## 4. Pruebas

### 4.1 Las 40 pruebas de Go y su equivalente

Regla de nombres: clase `<Tipo>Test` en el mismo paquete; el método se llama como la prueba de Go
sin `Test` y en lowerCamel. Las tablas de Go son pruebas parametrizadas.

**`domain_test.go` (11)**

| Prueba de Go | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestUUID_FormatParseAndVersion` | `UUIDTest#formatParseAndVersion` | — |
| `TestUUID_IsMonotonic` | `UUIDTest#isMonotonic` | — |
| `TestTypedIdentifiers` | `IdentifierTest#typedIdentifiers` | Por texto (`toString`/`parse`); la ida y vuelta JSON, en `json.DomainJsonTest#typedIdentifierRoundTrip` |
| `TestEntity_RejectsZeroIdentityAndComparesByTypeAndID` | `EntityTest#rejectsZeroIdentityAndComparesByTypeAndId` | «nil tipado»: no existe en Java; el caso `null` sí |
| `TestAggregate_EventsVersionAndMetadata` | `AggregateTest#eventsVersionAndMetadata` | — |
| `TestAggregateRoot_TypeSafety` | `AggregateTest#typeSafety` | Es garantía de compilación: la prueba asigna el agregado a `AggregateRoot<OrderId>` |
| `TestValidation_AccumulatesAndMerges` | `ValidationTest#accumulatesAndMerges` | — |
| `TestErrors_MatchSentinels` | `DomainExceptionTest#matchSentinels` | El caso `errors.Join`: no aplica (divergencia 2). El caso `&domain.ValidationError{}` sí se porta, con `new ValidationException()` |
| `TestPage` | `PageTest#page` | `Normalize()` se prueba como comportamiento del constructor |
| `TestFactoryFunc` | `FactoryTest#factoryFunc` | Con lambda (C11) |
| `TestValidators` | `ValidatorTest#validators` | — |

**`spec/spec_test.go` (4)**

| Prueba de Go | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestFields_EvaluateInMemory` (29 casos) | `FieldsTest#evaluateInMemory` (parametrizada, 29 casos) | «zero spec» se porta con `Spec.all()`; «any nil», con `any()` sin argumento; «time eq other zone», construyendo el instante desde otra zona |
| `TestComposition_BuildsFlatTranslatableTrees` | `SpecTest#compositionBuildsFlatTranslatableTrees` | — |
| `TestOrder_TypedComparison` | `OrderTest#typedComparison` | — |
| `TestOptionalTime` | `FieldsTest#optionalTime` | — |

**`traits/traits_test.go` (5)**

| Prueba de Go | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestActivation` | `ActivationTest#activation` | — |
| `TestValidity` | `ValidityTest#validity` | — |
| `TestAuditStamp` | `AuditedTest#auditStamp` | `Location() == time.UTC`: no aplica a `Instant` |
| `TestDiff` | `FieldChangeTest#diff` | Mapas nil → `Map.of()` |
| `TestTestFlag` | `TestFlagTest#testFlag` | — |

**`vocab/vocab_test.go` (19) y `vocab/premises_test.go` (1)**

| Prueba de Go | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestName` | `NameTest#name` | — |
| `TestEmail` | `EmailTest#email` | — |
| `TestPhone` | `PhoneTest#phone` | — |
| `TestURL` | `URLTest#url` | `Parsed().Host` → `host()` |
| `TestCountryAndCurrency` | `CountryAndCurrencyTest#countryAndCurrency` | — |
| `TestMoney` | `MoneyTest#money` | JSON: `json.DomainJsonTest#moneyJson` |
| `TestChainedDiscount` | `PercentageTest#chainedDiscount` | — |
| `TestStringMinPlaces` | `DecimalsTest#stringMinPlaces` | — |
| `TestPercentage` | `PercentageTest#percentage` | — |
| `TestDate` | `DateTest#date` | JSON: `json.DomainJsonTest#dateJson` |
| `TestValidPeriod` | `ValidPeriodTest#validPeriod` | JSON: `json.DomainJsonTest#emptyValidPeriodRoundTrip` y `#validPeriodRoundTrip` |
| `TestTags` | `TagTest#tags` | — |
| `TestIdentification` | `IdentificationTest#identification` | — |
| `TestActorAndFactReference` | `ActorAndFactReferenceTest#actorAndFactReference` | — |
| `TestDescriptionAndRemark` | `TextTest#descriptionAndRemark` | `var r vocab.Remark` cero: no aplica (la ausencia es `Optional.empty()`) |
| `TestRegionAndRegulation` | `RegulationTest#regionAndRegulation` | `vocab.Description{}` → `Optional.empty()` |
| `TestCheckDigits` | `CheckDigitsTest#checkDigits` | — |
| `TestIBAN` | `IBANTest#iban` | — |
| `TestParseDecimal_WithoutExponent` | `DecimalsTest#parseWithoutExponent` | — |
| `TestPremises` | `PremisesTest#premises` | — |

Total: 40 de 40 con equivalente. Cuatro sub-casos no tienen equivalente y llevan su motivo arriba:
el nil tipado, `errors.Join`, `Location()` y el `Remark` cero. Las cinco comprobaciones de ida y
vuelta JSON (`TestTypedIdentifiers`, `TestMoney`, `TestDate` y dos en `TestValidPeriod`) están en
`json.DomainJsonTest` (`typedIdentifierRoundTrip`, `dateJson`, `moneyJson`, `emptyValidPeriodRoundTrip`,
`validPeriodRoundTrip`).

### 4.2 Tablas generadas con Go

Además de las pruebas portadas, seis tablas fijan el comportamiento de lo que depende de la
biblioteca estándar de Go o de algoritmos con muchos casos. Son la salida de ejecutar Go 1.27.0
(no código derivado), se generaron con un programa desechable fuera del repositorio y están en
`src/test/resources/io/github/jhermoso/karpo/fw/domain/vocab/`. Cada prueba recorre todas las
filas y exige el mismo resultado: el mismo valor o el mismo error (campo, código y mensaje).

| Tabla | Qué ejecuta en Go | Prueba que la recorre |
|---|---|---|
| `documents-go.tsv` | `ValidCheckDigit`, `NormalizeDocumentNumber`, `NewIdentification`, `NewIBAN`, `NewPhone` y `NewPhoneWithDefault` de `karpo-fw-go` | `GoDocumentsTableTest` |
| `email-go.tsv` | `vocab.NewEmail` de `karpo-fw-go` | `EmailTest#everyRowOfTheGoTableGivesWhatGoGave` |
| `url-go.tsv` | `vocab.NewURL` de `karpo-fw-go` | `URLTest#everyRowOfTheGoTableGivesWhatGoGave` |
| `netip-go.tsv` | `netip.ParseAddr` | `GoNetipTest#everyRowOfTheGoTableGivesWhatGoGave` |
| `url-raw-go.tsv` | `net/url.Parse` y `URL.String` | `GoUrlTest#everyRowOfTheGoTableGivesWhatGoGave` |
| `mail-raw-go.tsv` | `net/mail.ParseAddress` | `MailAddrSpecTest#everyRowOfTheGoTableAgreesWithGo` |

Las pruebas corren con la región turca (`tr-TR`), para que ninguna conversión de caja dependa de
la región del equipo.

### 4.3 Mutación: los mutantes de `domain.vocab` que no mueren

PIT 1.30.2, paquete a paquete (2026-12-07). En `internal`, `domain`, `domain.spec` y
`domain.traits` mueren todos (96, 166, 262 y 53 mutantes). En `domain.vocab`, de 1.127 mutantes
mueren 1.112; los otros 15 están examinados uno a uno. Las líneas son las del fichero en esa fecha.

Diez son **equivalentes**: ninguna entrada los distingue, así que ninguna prueba puede matarlos.
Están en el código traducido de Go, que se conserva literal para poder cotejarlo con el original;
no se reescribe para quitarlos. Si alguno resultara distinguible, se mata con una fila más en la
tabla de Go correspondiente (§4.2), no cambiando el código.

| Fichero y línea | Mutación | Por qué ninguna entrada lo distingue |
|---|---|---|
| `GoUrl.java:291` (`parseNoFragment`) | `slash < 0` → `slash <= 0` | La línea está dentro de `if (!rest.startsWith("/"))`: la primera barra nunca está en la posición 0 |
| `GoUrl.java:361` (`parseHost`) | `closeBracketIdx < 0` → `<= 0` | Se llega con `[` en la posición 0, así que el último `]` nunca está en la 0 |
| `GoUrl.java:371` (`parseHost`), sin cobertura | `return null` → `return ""` | Inalcanzable: `validOptionalPort` sólo deja pasar la cadena vacía o `:` y dígitos, y desescapar eso no puede fallar |
| `GoUrl.java:379` (`parseHost`) | `zoneIdx >= 0` → `zoneIdx > 0` | Sólo cambia cuando lo que hay entre corchetes empieza por `%25`. Por las dos ramas el resultado es nulo o un texto que empieza por `%`, y `GoNetip.parseAddr` rechaza toda cadena cuyo primer carácter sea `%`: la URL se rechaza igual |
| `GoNetip.java:69` (`parseIPv4Fields`) | `s.charAt(i - 1)` → `s.charAt(i + 1)` | Dos puntos seguidos se rechazan igual: el original lo ve en el segundo punto (el anterior es un punto) y el mutante en el primero (el siguiente lo es). Los extremos los cubren antes `i == 0` e `i == s.length() - 1`, así que el índice nunca se sale. Todos los rechazos devuelven lo mismo |
| `GoNetip.java:132` (`parseIPv6`) | `(acc << 4) + (c - '0')` → `(acc << 4) - (c - '0')` | Del valor de un grupo sólo se observa `is4In6`: si el grupo es cero y si es `ffff`. Para los 69.904 grupos posibles de 1 a 4 dígitos hexadecimales, el original y el mutante coinciden en las dos preguntas (comprobado por enumeración, fuera del repositorio) |
| `MailAddrSpec.java:51` (`parseAddress`) | quita `p.skipSpace()` | `consumeAddrSpec` empieza saltándose los espacios, y una cadena de sólo espacios da «no hay dirección» por los dos caminos |
| `MailAddrSpec.java:68` (`consumeAddrSpec`) | quita `skipSpace()` | Su único llamante, `parseAddress`, acaba de saltárselos |
| `MailAddrSpec.java:202` (`isDtext`) | `return false` → `return true` para `[`, `]` y `\` | `]` nunca llega a `isDtext` (el bucle sale antes). Un literal con `[` o `\` se rechaza después igualmente, porque tiene que ser una dirección IP sin zona y `GoNetip` sólo admite dígitos hexadecimales, `.` y `:` |
| `MailAddrSpec.java:204` (`isDtext`) | `return isVchar(r)` → `return true` | Lo mismo: un carácter no visible dentro del literal hace que no sea una dirección IP |

Cinco acaban por **tiempo agotado**, que PIT cuenta como detectados: convierten un bucle en
infinito. Son `Money.java:114`, `:119` y `:123` (`allocate`: el reparto del resto no llega nunca al
total) y `Vocab.java:69` y `:71` (`unbytes`: el índice no avanza). La pasada de estas cifras se
hizo con los valores por defecto. Una pasada anterior, con esos dos métodos igual que ahora, se
repitió con `-DtimeoutFactor=4 -Dthreads=1`, como pide §8 de `docs/FORMA-DE-TRABAJO.md` para los
`TIMED_OUT`: los cinco siguieron sin acabar, porque el bucle no termina con ningún plazo.

### 4.4 Las 94 pruebas de Go de la capa de aplicación y su equivalente

Mismas reglas de nombres que §4.1, con una excepción heredada de las tareas 5 a 9: varias pruebas
de un mismo paquete de Go se agrupan en una clase JUnit por tipo principal (`AuthzTest`,
`VanillaLoggerTest`, `RegistryTest`, `SpanContextTest`, `VanillaTracerTest`), y el método conserva
el nombre de Go sin el prefijo del tipo. Las rutas de Go son relativas a `pkg/`; las clases JUnit, a
`io.github.jhermoso.karpo.fw`.

| Fichero de Go | Prueba de Go | JUnit | Adaptación |
|---|---|---|---|
| `application/approval/approval_test.go` | `TestApprovePermission` | `application.approval.ApprovalsTest#approvePermission` | — |
|  | `TestPolicies` | `application.approval.PolicyTest#policies` | `Fixed` con `Set` (div. 38) |
|  | `TestRequest_RecordsRequester` | `application.approval.ServiceTest#requestRecordsRequester` | — |
|  | `TestApprove_NeedsPermission` | `application.approval.ServiceTest#approveNeedsPermission` | — |
|  | `TestApprove_NotByRequesterEvenWithPermission` | `application.approval.ServiceTest#approveNotByRequesterEvenWithPermission` | — |
|  | `TestReject_NeedsComment` | `application.approval.ServiceTest#rejectNeedsComment` | — |
|  | `TestResolveTwice` | `application.approval.ServiceTest#resolveTwice` | — |
|  | `TestCancel_ByRequesterWithoutPermission` | `application.approval.ServiceTest#cancelByRequesterWithoutPermission` | — |
|  | `TestNoAuthorizationContext` | `application.approval.ServiceTest#noAuthorizationContext` | — |
|  | `TestRequest_OnePendingPerGroupAndTarget` | `application.approval.ServiceTest#requestOnePendingPerGroupAndTarget` | — |
| `application/authorization/resolver_test.go` | `TestResolver` | `application.authorization.DirectoryResolverTest#resolver` | — |
|  | `TestAuthenticators_FirstThatRecognizesTheCredentialsWins` | `application.authorization.DirectoryResolverTest#firstAuthenticatorThatRecognizesTheCredentialsWins` | — |
| `application/authz/authz_test.go` | `TestPermissionCodes` | `application.authz.AuthzTest#permissionCodes` | Pánico de `MustPermission` → `IllegalArgumentException` |
|  | `TestNewContext_Invariants` | `application.authz.AuthzTest#contextInvariants` | — |
|  | `TestHasPermission` | `application.authz.AuthzTest#hasPermission` | — |
|  | `TestAccessLevels_P2` | `application.authz.AuthzTest#accessLevels` | — |
|  | `TestRequire` | `application.authz.AuthzTest#require` | — |
|  | `TestResolutionErrors` | `application.authz.AuthzTest#resolutionErrors` | — |
|  | `TestServicePrincipalContext_DropsWildcard` | `application.authz.AuthzTest#servicePrincipalContextDropsTheWildcard` | — |
|  | `TestPolicyVersion_IsDeterministic` | `application.authz.AuthzTest#policyVersionIsDeterministic` | — |
|  | `TestScopeSpec` | `application.authz.AuthzTest#scopeSpec` | — |
| `application/context_test.go` | `TestActorFrom_FallsBackToAuthorization` | `application.ApplicationTest#actorFromFallsBackToAuthorization` | — |
| `application/hosting/host_test.go` | `TestHost_OrdersModulesByDependencies` | `application.hosting.HostTest.OrdersModulesByDependencies` (cuatro pruebas anidadas) | — |
| `application/ids_test.go` | `TestParseIDs_SplitsTrimsAndSkipsEmpty` | `application.IdsTest#splitsTrimsAndSkipsEmpty` | — |
|  | `TestParseIDs_DeduplicatesAfterParsingKeepingFirstOrder` | `application.IdsTest#deduplicatesAfterParsingKeepingFirstOrder` | — |
|  | `TestParseIDs_EmptyIsAnEmptyNonNilList` | `application.IdsTest#emptyIsAnEmptyList` | nil frente a lista vacía → `Optional.empty()` frente a `Optional.of(List.of())` |
|  | `TestParseIDs_MalformedGivesOneFormatError` | `application.IdsTest#malformedGivesOneFormatError` | — |
|  | `TestParseIDs_ZeroIdentityIsAFormatError` | `application.IdsTest#zeroIdentityIsAFormatError` | — |
|  | `TestParseIDs_ExactlyTheMaximumPasses` | `application.IdsTest#exactlyTheMaximumPasses` | — |
|  | `TestParseIDs_OneOverTheMaximumIsARangeError` | `application.IdsTest#oneOverTheMaximumIsARangeError` | — |
|  | `TestParseIDs_DuplicatesDoNotCountTowardsTheMaximum` | `application.IdsTest#duplicatesDoNotCountTowardsTheMaximum` | — |
| `application/messaging/messaging_test.go` | `TestValidType` | `application.messaging.MessagingTest#validType` | — |
|  | `TestRecorder_TranslatesInTheUnitOfWork` | `application.messaging.RecorderTest#translatesInTheUnitOfWork` | — |
|  | `TestConsumer_InboxMakesRedeliveryHarmless` | `application.messaging.ConsumerTest#inboxMakesRedeliveryHarmless` | Los sobres llevan `source`, `occurredAt` y datos completos (Go usa sobres sin ellos para el tipo desconocido y el sobre sin id) |
|  | `TestRelay_ThroughTheInProcessBroker` | `application.messaging.MessagingRelayTest#throughTheInProcessBroker` | — |
| `application/messaging/panic_test.go` | `TestConsumer_PanicsAndEnvelopesWithoutIdAreCounted` | `application.messaging.ConsumerTest#panicsAndEnvelopesWithoutIdAreCounted` | El «pánico» es una `IllegalStateException` que se relanza tal cual (div. 37); el sobre sin id se lee de un JSON con `"id":""`; `data` `{}` se prueba aparte en `undecodableDataIsCountedAsError` |
| `application/orchestration/audit_test.go` | `TestOrchestrator_AuditTrail` | `application.orchestration.OrchestratorAuditTest#auditTrail` | Además, el `AuditRecord` producido se escribe y se vuelve a leer con `Json` |
|  | `TestOrchestrator_AuditRolledBackWithTheCommand` | `application.orchestration.OrchestratorAuditTest#auditRolledBackWithTheCommand` | `assertSame(boom, …)` (C20) |
| `application/orchestration/orchestration_test.go` | `TestOrchestrator_RecordsEventsInTheSameUnitOfWork` | `application.orchestration.OrchestratorTest#recordsEventsInTheSameUnitOfWork` | — |
|  | `TestOrchestrator_FailedBehaviourPersistsNothing` | `application.orchestration.OrchestratorTest#failedBehaviourPersistsNothing` | — |
|  | `TestOrchestrator_ExecuteReturnsTypedResult` | `application.orchestration.OrchestratorTest#executeReturnsTypedResult` | — |
|  | `TestOrchestrator_DeleteAndNotFound` | `application.orchestration.OrchestratorTest#deleteAndNotFound` | — |
|  | `TestOrchestrator_PublishesAfterCommit` | `application.orchestration.OrchestratorTest#publishesAfterCommit` | `EventsNotPublishedException` con causa y suprimidas |
| `application/outbox/outbox_test.go` | `TestOutboxRelay_DeliversDecodedEventsAtLeastOnce` | `application.outbox.RelayTest#deliversDecodedEventsAtLeastOnce` | — |
| `application/outbox/pending_age_test.go` | `TestRelay_PendingAgeOfRelaysSharingAName` | `application.outbox.RelayTest#pendingAgeOfRelaysSharingAName` | — |
| `application/outbox/relay_log_test.go` | `TestRelay_IsNotSilentByDefault` | `application.outbox.RelayLogTest#isNotSilentByDefault` | `slog.SetDefault` → `Log.setDefault(VanillaLogger.text(…))` |
|  | `TestRelay_CanBeSilencedOnPurpose` | `application.outbox.RelayLogTest#canBeSilencedOnPurpose` | — |
| `application/pipeline/logging_test.go` | `TestLogging_CarriesTheCorrelationWithAnyLogger` | `application.pipeline.LoggingTest#carriesTheCorrelationWithAnyLogger` | El registrador que no lee el contexto es `CapturingLogger` puesto con `Log.setDefault` |
|  | `TestDefault_PassesTheContextToSlog` | `application.pipeline.LoggingTest#defaultPassesTheContextToTheProcessLogger` | `slog.SetDefault` → `Log.setDefault(VanillaLogger.json(…))` (div. 31) |
| `application/pipeline/observed_test.go` | `TestObserved_OutcomeFollowsTheTaxonomy` | `application.pipeline.ObservedTest#outcomeFollowsTheTaxonomy` | `request` es el nombre de clase Java (div. 6) |
|  | `TestObserved_SpanIsAChildOfTheCallerSpan` | `application.pipeline.ObservedTest#spanIsAChildOfTheCallerSpan` | — |
|  | `TestObserved_WithoutDestinationsDoesNothing` | `application.pipeline.ObservedTest#withoutDestinationsDoesNothing` | — |
|  | `TestLogging_TakesTheCorrelationFromTheContext` | `application.pipeline.LoggingTest#takesTheCorrelationFromTheContext` | — |
| `application/pipeline/pipeline_test.go` | `TestMiddleware_ChainOrderValidationTransactionAndIdempotency` | `application.pipeline.PipelineTest#chainOrderValidationTransactionAndIdempotency` | — |
|  | `TestRetryOnConflict` | `application.pipeline.PipelineTest#retryOnConflict` | — |
|  | `TestIdempotent_KeyBelongsToTheCallerAndToTheRequest` | `application.pipeline.PipelineTest#idempotentKeyBelongsToTheCallerAndToTheRequest` | El contexto de autorización se construye validado (humano con party) |
| `domain/approval/approval_test.go` | `TestNew_RaisesRequested` | `domain.approval.RequestTest#newRaisesRequested` | — |
|  | `TestNew_Validates` | `domain.approval.RequestTest#newValidates` | — |
|  | `TestApprove_RaisesApprovedWithPayload` | `domain.approval.RequestTest#approveRaisesApprovedWithPayload` | — |
|  | `TestRequesterCannotResolve` | `domain.approval.RequestTest#requesterCannotResolve` | — |
|  | `TestRejectNeedsComment` | `domain.approval.RequestTest#rejectNeedsComment` | — |
|  | `TestCancel_OnlyRequester` | `domain.approval.RequestTest#cancelOnlyRequester` | — |
|  | `TestResolvedOnlyOnce` | `domain.approval.RequestTest#resolvedOnlyOnce` | — |
|  | `TestPendingKey` | `domain.approval.RequestTest#pendingKey` | — |
| `events/inprocess/bus_test.go` | `TestBus_TypedSubscribeAndUnsubscribe` | `events.inprocess.BusTest#typedSubscribeAndUnsubscribe` | — |
|  | `TestBus_WildcardAndJoinedErrors` | `events.inprocess.BusTest#wildcardAndJoinedErrors` | — |
|  | `TestBus_ContextCancelled` | `events.inprocess.BusTest#contextCancelled` | — |
|  | `TestRegistry_RoundTrip` | `events.RegistryTest#roundTrip` | — |
| `time/fake/fake_test.go` | `TestFakeClock` | `time.fake.FakeClockTest#fakeClock` | — |
| `cache/memory/memory_test.go` | `TestMemoryCache_BasicOperations` | `cache.memory.MemoryCacheTest#basicOperations` | — |
|  | `TestMemoryCache_TTL_WithFakeClock` | `cache.memory.MemoryCacheTest#ttlWithFakeClock` | — |
|  | `TestMemoryCache_Concurrent` | `cache.memory.MemoryCacheTest#concurrent` | — |
| `log/vanilla/context_test.go` | `TestVanillaLogger_ReadsTheContext` | `log.vanilla.VanillaLoggerTest#readsTheContext` | — |
|  | `TestVanillaLogger_WithoutContextAddsNothing` | `log.vanilla.VanillaLoggerTest#withoutContextAddsNothing` | — |
|  | `TestVanillaLogger_ExplicitAttributeWins` | `log.vanilla.VanillaLoggerTest#explicitAttributeWins` | — |
|  | `TestVanillaLogger_TextAlsoReadsTheContext` | `log.vanilla.VanillaLoggerTest#textAlsoReadsTheContext` | — |
| `log/vanilla/vanilla_test.go` | `TestVanillaLogger_JSON` | `log.vanilla.VanillaLoggerTest#json` | — |
|  | `TestVanillaLogger_With` | `log.vanilla.VanillaLoggerTest#with` | — |
| `metrics/vanilla/vanilla_test.go` | `TestRegistry_ExposesACounterAndAHistogram` | `metrics.vanilla.RegistryTest#exposesACounterAndAHistogram` | — |
|  | `TestRegistry_SameNameSameInstrument` | `metrics.vanilla.RegistryTest#sameNameSameInstrument` | — |
|  | `TestRegistry_EscapesLabelValues` | `metrics.vanilla.RegistryTest#matchesTheGoExpositionLineByLine` | La exposición dorada de Go incluye valores de etiqueta con `"`, `\` y salto de línea |
|  | `TestRegistry_ConcurrentUse` | `metrics.vanilla.RegistryTest#concurrentUse` | — |
|  | `TestRegisterRuntime` | `metrics.vanilla.RegistryTest#registerRuntime` | — |
|  | `TestNoop` | `metrics.vanilla.RegistryTest#noop` | — |
|  | `TestRegistry_ConcurrentRecordingAndExport` | `metrics.vanilla.RegistryTest#concurrentRecordingAndExport` | — |
| `trace/trace_test.go` | `TestParseTraceParent` | `trace.SpanContextTest#parseTraceParent` | — |
|  | `TestTraceParent_RoundTrip` | `trace.SpanContextTest#traceParentRoundTrip` | — |
|  | `TestNoop_LeavesContextUntouched` | `trace.SpanContextTest#noopLeavesTheContextUntouched` | — |
|  | `TestStartConfig` | `trace.SpanContextTest#startConfig` | — |
| `trace/vanilla/vanilla_test.go` | `TestTracer_ParentAndChildShareTheTrace` | `trace.vanilla.VanillaTracerTest#parentAndChildShareTheTrace` | — |
|  | `TestTracer_ContinuesARemoteParent` | `trace.vanilla.VanillaTracerTest#continuesARemoteParent` | — |
|  | `TestTracer_Sampling` | `trace.vanilla.VanillaTracerTest#sampling` | — |
|  | `TestRecorder_KeepsTheLastSpans` | `trace.vanilla.VanillaTracerTest#recorderKeepsTheLastSpans` | — |
|  | `TestLogExporter_WritesSpansAtDebug` | `trace.vanilla.VanillaTracerTest#logExporterWritesSpansAtDebug` | — |

Total: 94 de 94 con equivalente. Además de las portadas hay pruebas propias (negativas, de bordes y
de telemetría) en cada paquete, y pruebas con varios hilos: `BusThreadsTest`, `BrokerThreadsTest`,
`MemoryCacheThreadsTest`, `RelayThreadsTest` (cuatro relays a la vez sobre 200 mensajes, ocho
registradores, `run` cancelado desde otro hilo, un solo indicador por nombre),
`IdempotentThreadsTest` (misma clave y petición, misma clave con peticiones distintas, claves
distintas), `ConsumerTest#handlersCanBeRegisteredWhileMessagesAreHandled`,
`DirectoryResolverTest#memoryDirectoryIsSafeAcrossThreads` y las de `Context`, `Log`, `Json` y
métricas.

### 4.5 Tablas generadas con Go para la capa de aplicación

Generadas con Go 1.27.0 contra la copia fijada, con un programa desechable fuera del repositorio,
en `src/test/resources/io/github/jhermoso/karpo/fw/<paquete>/`.

| Tabla | Qué ejecuta en Go | Prueba que la recorre |
|---|---|---|
| `internal/json-valid-go.tsv` | `encoding/json.Valid` | `internal.GoJsonTest` |
| `internal/float-g-go.tsv` | `strconv.FormatFloat` (`'g'` y el formato de `encoding/json`) | `internal.GoFloatTest` |
| `json/approval-go.json`, `json/sample-go.json`, `json/vocab-text-go.json`, `json/decimal-go.json` | `json.Marshal` de los eventos de aprobación, de un evento con los tres identificadores y los instantes, de los trece tipos de texto y de decimales | `json.JsonGoldenTest` |
| `json/domain-go.json` | `json.Marshal` de los catorce tipos de la regla 14 | `json.DomainGoldenTest` |
| `application/application-go.json` | `json.Marshal` de `Envelope`, `ImportProvenance`, `authz.Context`, `Resolution`, `MigrationStatus` y `AuditRecord` | `application.ApplicationGoldenTest` |
| `application/authz/policy-version-go.tsv` | `authz.PolicyVersion` | `application.authz.AuthzTest#policyVersionMatchesGo` |
| `log/vanilla/slog-text-go.tsv`, `log/vanilla/slog-json-go.tsv` | Los manejadores de texto y JSON de `slog` | `log.vanilla.HandlersGoldenTest` |
| `metrics/vanilla/prometheus-go.txt` | La exposición de `metrics/vanilla` | `metrics.vanilla.RegistryTest#matchesTheGoExpositionLineByLine` |

### 4.6 Mutación de la capa de aplicación

PIT 1.30.2, paquete a paquete (2026-12-08), con las pruebas del propio paquete (orden de §8 de
`docs/FORMA-DE-TRABAJO.md`). Se han medido todos los paquetes con código nuevo de esta rama:
`domain` (`Context`), `domain.approval`, `internal`, `json`, `time`, `cache`, `log`, `trace`,
`metrics` (con sus `vanilla`), `events`, `messaging.inprocess`, `application` (raíz), `.authz`,
`.authorization`, `.outbox`, `.orchestration`, `.messaging`, `.hosting`, `.approval` y
`.pipeline`. Todos los mutantes mueren salvo los de las dos tablas siguientes.

**Supervivientes, todos equivalentes** (ninguna entrada los distingue):

| Fichero y línea | Mutación | Por qué es equivalente |
|---|---|---|
| `Relay.java:169` (`oldestPendingAge`) | `return 0` → `return 0.0d` | Es el mismo valor |
| `Context.java:165` (`clampNanos`) | `>=` → `>` contra `Scope.MAX` | En la igualdad las dos ramas devuelven `Scope.MAX.toNanos()` |
| `Context.java:231` (constructor de `Scope`) | `parent.deadline - deadline < 0` → `<= 0` | Con plazos iguales se hereda un plazo idéntico |
| `GoFloat.java:26` (`format`) | `v > 0` → `v >= 0` | Sólo se llega con `v` infinito, que nunca es 0 |
| `GoFloat.java:57` (`Digits.of`) | `1 / v < 0` → `<= 0` | `1 / v` sólo vale 0 si `v` es infinito, y aquí `v` es finito (el `+0`/`-0` sí está en la tabla y mata `v < 0` → `v <= 0`) |
| `GoFloat.java:72` (`Digits.of`) | `digits.charAt(1) >= '5'` → `> '5'` | Con la segunda cifra en 5, ninguna cifra sola lee como el valor: haría falta un semi-ulp de 0,5 unidades de la última cifra, y sólo `±MIN_VALUE` y `±2·MIN_VALUE` llegan a 0,25, que `Double.toString` da como «4.9» y «9.9». Los dos redondeos fallan igual |
| `GoFloat.java:91` (`exponential`) | `exponent < 0` → `<= 0` | Con exponente 0 nunca se escribe en exponencial (`format` lo hace con `< -4` o `>= 6`; `json`, con `< 1e-6` o `>= 1e21`) |
| `GoJson.java:133` (`literal`) | `return false` → `return true` | Sin avanzar, el carácter siguiente es `t`, `f` o `n`, que nunca puede seguir a un valor: la entrada se rechaza igual |
| `GoJson.java:155` (`string`) | `i + 4 > s.length()` → `>=` | Con exactamente cuatro cifras al final falta la comilla de cierre: se rechaza igual unos pasos después |
| `Rules.java:750` (`Deferred.readsAsAbsent`) | `return false` | Una regla diferida sólo existe en un ciclo de tipos, y el ciclo pasa siempre por una regla de objeto, cuya `readsAsAbsent` es la heredada (`false`) |
| `TextHandler.java:69` (`needsQuoting`) | `cp < 0x20` → `<= 0x20` | `0x20` es el espacio, que la condición ya cita |
| `TextHandler.java:129` (`escaped`) | `cp < 0x10000` → `<=` | `U+10000` es imprimible y nunca llega aquí |
| `TextHandler.java:149` y `:150` (`duration`) | `nanos < 0` → `<= 0` | `nanos == 0` sale antes con `"0s"` |
| `JsonHandler.java:82` (`string`) | `c >> 8` → `c << 8` (con `& 0xF`) | Sólo se escapan `c < 0x20`, `U+2028` y `U+2029`: su segunda cifra hexadecimal es 0 en los dos casos |
| `Attr.java:23` (`pairs`) | `args.length / 2` → `* 2` | Es la capacidad inicial de la lista |
| `VanillaTracer.java:97` (`sample`) | `ratio <= 0` → `< 0` | Con `ratio == 0` el umbral es 0 y ningún id queda por debajo |
| `Registry.java:111` (`key`) | `i > 0` → `>= 0` | Añade el separador también delante de la primera etiqueta: la clave sigue siendo inyectiva |
| `Registry.java:388` (`promLabels`) | `i + 1 < size` → `<=` | La lista de etiquetas siempre tiene un número par de elementos |
| `Registry.java:413` (`gcCycles`) | `c > 0` → `>= 0` | Sumar 0 no cambia el total |
| `Bus.java:40` (`subscribe`) | `++counter` → `--counter` | Los ids sólo tienen que ser distintos entre sí, y lo siguen siendo |

**Muertos en esta vuelta** (antes sobrevivían o no tenían cobertura): las fronteras de plazo de `Context` (`cause`, `cancel` y `await`), que ahora pasan por la función pura `Context.expired` (`ContextTest#expiredIncludesTheExactInstantAndSurvivesWrapAround`: en la igualdad ya ha vencido, como en Go, y `await` nunca llega a `wait(0, 0)`, que espera para siempre); el segundo candidato de una cifra de `GoFloat`, que se quita porque nunca hace falta (la cota está en el comentario de `Digits.of`; `GoFloatTest#smallestSubnormalsGiveTheShortestRoundTripDigits` recorre `±k·MIN_VALUE` con `k ≤ 20`, el único conjunto donde el atajo de una cifra puede actuar, contra un oráculo); `Context.java:198` (quitar
`detach()` en `close`; `ContextTest#closeReleasesTheChildFromItsParentButCancelDoesNot`),
`Domain.java:63` y `:67` (sólo corrían al iniciar la tabla; `DomainRulesTest#registerBuildsEveryDomainShapeAgain`
las repite), los siete `NO_COVERAGE` de `application.authz` (`AuthzJsonTest`), los de `PipelineEdgesTest`
(`Pipeline.java:176` y `:224`) y `DirectoryResolver.java:90`, que desaparece con la rama (divergencia 51).

**`TIMED_OUT`** (PIT los cuenta como detectados): el mutante impide que la prueba termine.

| Fichero y línea | Mutación | Por qué no termina |
|---|---|---|
| `Context.java:290` (`cancel`) | quitar `notifyAll()` | Quien espera en `awaitDone` no se despierta hasta su tope (`ContextTest#cancelWakesAWaiterAtOnce`) |
| `Context.java:314` (tres), `:319`, `:320`, `:321` (`await`) | cambiar las restas, la división o las condiciones; quitar `wait` | La espera calcula mal lo que falta o no espera nunca y gira |
| `MemoryDirectory.java:36`, `:55`, `:68` | quitar un `unlock` | El siguiente que coge el cerrojo se bloquea |
| `Bus.java:43`, `:51`, `:70` | quitar un `unlock` | Igual |
| `Broker.java:41`, `:48`, `:64` | quitar un `unlock` | Igual |
| `Lines.java:40` (`handle`) | quitar un `unlock` | Igual |
| `GoJson.java:153` (`string`) | `i++` → `i--` tras la barra | El analizador vuelve atrás y no avanza |
| `TextHandler.java:175` (`fraction`) | invertir la condición del relleno | El bucle de relleno no acaba |
| `VanillaTracer.java:109` y `:110` (`randomId`) | quitar `nextBytes`; invertir la condición | El id sale todo ceros y se repite sin fin |
| `Relay.java:187`, `:213`, `:226`, `:231`, `:233`, `:238`, `:260` (dos) | quitar la entrega, el marcado o el incremento; invertir la condición de salida | El bucle de las pruebas (`do … while (n > 0)` y `run` hasta vaciar) no termina |
| `Pipeline.java:88` y `:92` (`retryOnConflict`) | `i++` → `i--`; invertir `i >= total` | El bucle de reintentos no termina (el de `:92` a veces lo mata la prueba antes del tope) |

Los de `Relay` y `Pipeline` se repitieron con `-DtimeoutFactor=4 -Dthreads=1` con el mismo resultado.

Las filas de `Context` salen de dos ejecuciones de PIT del 2026-12-08 sobre el árbol del commit
que sigue a `ab94b2b` (iguales las dos: 75 muertos, 2 supervivientes, `:165` y `:231`, y 7
`TIMED_OUT`). Los mutantes que dependen del reloj (por ejemplo `:192`, `:264`, `:284` y `:310`)
salen unas veces `TIMED_OUT` y otras `KILLED`; en los dos casos quedan detectados. El
`end - now` → `end + now` de `:314`, que antes sobrevivía, lo detecta
`ContextTest#awaitDoneStopsAtMaxWhenTheDeadlineIsFurther` (plazo de 1 h, `awaitDone(30 ms)`
devuelve `false` a tiempo); el simétrico `deadline + now`, la cota de tiempo de
`ContextTest#aDeadlineEndsTheContextByItself`.

## 5. Pendiente

- Lo demás, en `BACKLOG.md`.
