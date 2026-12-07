# Correspondencias Go ↔ Java

Referencia: `karpo-fw-go` v0.5.0 (`73b0cb0`); `pkg/domain` idéntico al de v0.3.0. Las rutas de Go
sin prefijo son relativas a `pkg/domain/` de la referencia.

Este documento dice, para cada cosa portada, a qué corresponde en Go y en qué se aparta. Manda el
contrato, no la forma (`CLAUDE.md`, «La regla de fidelidad»). Las convenciones de §1 valen para el
resto del framework: una tarea posterior las sigue, y cambiarlas es una decisión de Javier.

## 1. Convenciones

| N.º | Convención | Regla | Por qué |
|---|---|---|---|
| C1 | **Contexto** | `context.Context` → `domain.Context`, objeto inmutable explícito, **primer parámetro** de toda operación que en Go lo recibe. Nunca estado ambiental (`ThreadLocal`, `ScopedValue`). Hoy sólo lleva valores; la cancelación y el plazo se añadirán como métodos nuevos (la clase es final: ampliarla no rompe a nadie) | Es lo que hace Go, y deja a la vista de qué depende cada operación |
| C2 | **Errores** | Jerarquía sellada de excepciones no comprobadas, una clase por centinela. Véase §1.1 | `errors.Is` pasa a ser `catch`; los datos del error viajan en la excepción |
| C3 | **Genéricos** | `Class<T>` explícito sólo donde Go decide comportamiento por el tipo en ejecución sin tener un valor. Véase §1.2 | Java borra los tipos genéricos |
| C4 | **Ausencia** | No hay instancias «cero». Retornos opcionales con `Optional`; ningún parámetro ni retorno es `null`. Un `null` donde Go valida el cero lanza esa misma `ValidationException` (`currency/required`, `name/required`, `justification/required`, `partyId/required`, `from/required`, `factId/required`, `country/required`); en el resto, `NullPointerException`. Conservan `isZero()`: `Identifier`, `UUID`, `LongID`, `Premises` | El valor cero es un rasgo de Go; en Java la ausencia se dice con `Optional` |
| C5 | **Nombres** | Los nombres de **tipo** se conservan (`UUID`, `LongID`, `IBAN`, `URL`, `ValidPeriod`…), salvo: sufijo `Error` → `Exception`; choque con palabra reservada. Los **métodos**, en lowerCamel con los acrónimos como palabra (`baseUuid()`, `isZero()`). Aritmética y comparación con el nombre del JDK (`subtract`, `multiply`, `negate`, `compareTo`, `size`) | Mismo concepto, forma de Java |
| C6 | **Fábricas y constructores** | `NewX`/`MustX` de un **valor** → una fábrica estática `X.of(...)` que lanza; `ParseX` → `X.parse`. Los `record` validan y normalizan además en su constructor canónico. Van con **constructor público**: (a) las excepciones; (b) los componentes mutables con estado (`Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`), cuyo `new` equivale al valor cero útil de Go; su reconstrucción desde persistencia es `X.restored(...)`. Las clases base abstractas, con constructor protegido | `Must*` existe en Go porque el error se devuelve; en Java la fábrica ya lanza |
| C7 | **`record` o clase** | `record` cuando el constructor canónico puede validar y normalizar los componentes tal como llegan. Clase final con constructor privado y `equals`/`hashCode`/`toString` propios cuando no | Un `record` no puede esconder su constructor |
| C8 | **Texto** | `String()` → `toString()`, que devuelve el texto canónico. `MarshalText`/`UnmarshalText` → `toString()` y la fábrica. La forma en el cable (JSON, `""` ↔ ausente, nombres de campo, `omitempty`) es obligación de la tarea que traiga Jackson (`BACKLOG.md`) | El dominio sólo usa el JDK |
| C9 | **Igualdad** | `Equal` → `equals`/`hashCode` con la misma semántica. `Equaler[T]` (`value_object.go:25-27`, sin usuarios) desaparece | En Java la igualdad por valor es `equals` |
| C10 | **Retornos dobles** | `(valor, ok)` → `Optional`; `(valor, error)` → valor o excepción | — |
| C11 | **Adaptadores de función** | `FactoryFunc`, `UnitOfWorkFunc`, `ValidatorFunc` desaparecen: las interfaces son `@FunctionalInterface` | Una lambda ya es la interfaz |
| C12 | **Sellado** | Método no exportado de Go → `sealed` o miembro con acceso de paquete | — |
| C13 | **Decimales** | `BigDecimal`. La escala de un resultado no es contrato; el texto canónico se obtiene con `Decimals`. Nunca `BigDecimal.toString()`, `equals` ni `divide` sin escala | `BigDecimal.equals` distingue `10.0` de `10.00` y `toString` puede escribir exponente |
| C14 | **Tiempo** | `time.Time` → `Instant` (sin zona: `.UTC()` no aplica); `Duration`, `ZoneId`, `DayOfWeek`, `Month`; `Clock` → `java.time.InstantSource` | — |
| C15 | **Varargs y listas** | Varargs genéricos sólo en métodos `static` o `final` con `@SafeVarargs`; en métodos de interfaz, `List<…>` | Evita avisos de contaminación del montón en quien llama |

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
- **Las excepciones de dominio no se envuelven** en otra excepción: quien necesita añadir contexto
  lanza otra de la misma categoría con detalle. Una causa técnica se conserva con `initCause`.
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
`MarshalJSON`/`UnmarshalJSON` (`Money`, `ValidPeriod`) quedan pendientes de la serialización (§5);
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

## 4. Pruebas

### 4.1 Las 40 pruebas de Go y su equivalente

Regla de nombres: clase `<Tipo>Test` en el mismo paquete; el método se llama como la prueba de Go
sin `Test` y en lowerCamel. Las tablas de Go son pruebas parametrizadas.

**`domain_test.go` (11)**

| Prueba de Go | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestUUID_FormatParseAndVersion` | `UUIDTest#formatParseAndVersion` | — |
| `TestUUID_IsMonotonic` | `UUIDTest#isMonotonic` | — |
| `TestTypedIdentifiers` | `IdentifierTest#typedIdentifiers` | Ida y vuelta JSON: pendiente de la serialización; se porta por texto (`toString`/`parse`) |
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
| `TestMoney` | `MoneyTest#money` | JSON: pendiente de la serialización |
| `TestChainedDiscount` | `PercentageTest#chainedDiscount` | — |
| `TestStringMinPlaces` | `DecimalsTest#stringMinPlaces` | — |
| `TestPercentage` | `PercentageTest#percentage` | — |
| `TestDate` | `DateTest#date` | JSON: pendiente |
| `TestValidPeriod` | `ValidPeriodTest#validPeriod` | JSON (dos comprobaciones): pendiente |
| `TestTags` | `TagTest#tags` | — |
| `TestIdentification` | `IdentificationTest#identification` | — |
| `TestActorAndFactReference` | `ActorAndFactReferenceTest#actorAndFactReference` | — |
| `TestDescriptionAndRemark` | `TextTest#descriptionAndRemark` | `var r vocab.Remark` cero: no aplica (la ausencia es `Optional.empty()`) |
| `TestRegionAndRegulation` | `RegulationTest#regionAndRegulation` | `vocab.Description{}` → `Optional.empty()` |
| `TestCheckDigits` | `CheckDigitsTest#checkDigits` | — |
| `TestIBAN` | `IBANTest#iban` | — |
| `TestParseDecimal_WithoutExponent` | `DecimalsTest#parseWithoutExponent` | — |
| `TestPremises` | `PremisesTest#premises` | — |

Total: 40 de 40 con equivalente. Nueve sub-casos no tienen equivalente y llevan su motivo arriba:
las cinco comprobaciones de ida y vuelta JSON (`TestTypedIdentifiers`, `TestMoney`, `TestDate` y
dos en `TestValidPeriod`), el nil tipado, `errors.Join`, `Location()` y el `Remark` cero.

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

## 5. Pendiente

- `pkg/domain/approval`: **no portado** (fuera del alcance de la primera entrega).
- Serialización JSON y de texto (`MarshalJSON`, `MarshalText` y sus inversas): llegará con Jackson,
  junto con las cinco comprobaciones de ida y vuelta JSON de §4.1.
- Lo demás, en `BACKLOG.md`.
