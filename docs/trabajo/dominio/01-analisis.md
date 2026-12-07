# Análisis — tarea «dominio» (rehecho con las respuestas del asesor)

Todo lo de `karpo-fw-go` está leído en la copia fijada `.work/karpo-fw-go` (`git rev-parse HEAD` = `c5a95977eb10f820c9140a3533b0e0bea56355e7`, `git describe --tags` = `v0.3.0`, árbol limpio antes y después). Las rutas de Go son relativas a `.work/karpo-fw-go/pkg/domain/`. «Comprobado (Go)» y «Comprobado (JDK 25)» quieren decir: ejecutado en esta sesión con un programa desechable fuera del repositorio (Go 1.27.0 con `shopspring/decimal v1.4.0`; OpenJDK 25.0.5). No se ha escrito nada en el repositorio ni en la copia fijada.

---

## 1. Situación de partida

### 1.1 Lo que hay en `karpo-fw-java` (rama `carril/dominio`, limpia)

| Qué | Estado | Respaldo |
|---|---|---|
| Código Java, `pom.xml`, `src/` | No existen | `ls` de la raíz: sólo `.claude`, `.mvn`, `docs`, `CLAUDE.md`, `LICENSE`, `README.md`, `mvnw`, `mvnw.cmd`, `.gitignore`, `.gitattributes` |
| `docs/correspondencias.md` | No existe: no hay ninguna convención Go↔Java fijada todavía | `ls docs` → `FORMA-DE-TRABAJO.md`, `PULSO.md`, `trabajo/` |
| Memoria de tareas | Sólo `docs/trabajo/dominio/00-cuestionarios.md` | `ls docs/trabajo/dominio` |
| Envoltorio de Maven | `mvnw` 3.3.4, Maven 3.9.16, `distributionType=only-script`, con `distributionSha256Sum` | `.mvn/wrapper/maven-wrapper.properties` |
| JDK | Con `JAVA_HOME` de máquina, `.\mvnw.cmd -v` dice `Apache Maven 3.9.16` y `Java version: 25.0.5.1`; `Default locale: es_ES, platform encoding: UTF-8` | orden ejecutada |
| `.gitignore` | Ya ignora `target/` y `.work/` | `.gitignore` |
| README | «Estado: se está empezando. Todavía no hay código»; el orden de trabajo pone el dominio primero | `README.md` |
| Reglas | Dominio sólo JDK; en pruebas JUnit; plugins: los de Maven, JaCoCo y PIT con su adaptador de JUnit | `CLAUDE.md` «Reglas fijas» |

Versiones disponibles hoy en Maven Central (leídas de `maven-metadata.xml`; **su compatibilidad con JDK 25 no está probada**, ver §3.3): `junit-jupiter` 6.1.3 (línea 5: 5.14.5), `jacoco-maven-plugin` 0.8.16, `pitest-maven` 1.30.2, `pitest-junit5-plugin` 1.2.3 (última publicación 2025-05-20), `maven-surefire-plugin` 3.6.1, `maven-compiler-plugin` 3.16.0, `maven-enforcer-plugin` 3.7.0.

### 1.2 Tamaño y forma de lo que se porta

- `wc -l`: raíz de `domain` 827 líneas de código + 277 de pruebas; `spec` 821 + 152; `traits` 307 + 130; `vocab` 2.110 + 515. `approval` (503 líneas, 8 pruebas) queda fuera.
- Dependencias entre paquetes (imports reales): `spec` no importa nada del framework; `domain` importa `spec` (`page.go:6`, `repository.go:6`); `vocab` importa `domain`; `traits` importa `domain` y `vocab`. Ningún paquete del alcance importa `approval` (`grep "domain/approval"` fuera de su carpeta: sin resultados). El orden sin ciclos es `spec → domain → vocab → traits`.
- Única dependencia externa: `shopspring/decimal`, sólo en `vocab` (`decimal.go`, `money.go`, `percentage.go`).
- Las pruebas de Go pasan en la copia fijada: `go test -count=1 -cover` da **domain 78,1 %, spec 66,0 %, traits 90,9 %, vocab 70,9 %** de sentencias. Consecuencia: portar las 40 pruebas una a una no garantiza el 80 % de líneas por paquete de JaCoCo en `domain`, `spec` ni `vocab`; harán falta pruebas JUnit añadidas (lista de funciones sin cubrir en §1.8).

### 1.3 Paquete `domain` (raíz), fichero a fichero

**`entity.go`**
- `Entity[ID Identifier]` (interfaz: `ID() ID`, l. 22-24). `BaseEntity[ID]` incrustable con `id` privado (l. 27-29).
- `NewBaseEntity(id)`: si `id.IsZero()` devuelve `ErrInvalidIdentity` envuelto con el mensaje `"%w: %T must not be zero"`, donde `%T` es el tipo del identificador (l. 32-38). `ID()` (l. 41).
- `SameIdentity(a, b)`: falso si alguno es nil (también nil tipado, `isNil` l. 52-62); verdadero si mismo tipo concreto (`reflect.TypeOf`) y mismo id (l. 45-50).
- El comentario de paquete (l. 8-13) explica que las clases abstractas de C# pasaron a structs incrustables porque Go no tiene despacho dinámico.

**`aggregate.go`**
- `AggregateRoot[ID]`: `Entity[ID]` + `AggregateType() string`, `Version() int64` (0 = nunca persistido), `PendingEvents() []Event`, `ClearEvents()`; **sellada** con dos métodos no exportados, `aggregateRoot()` y `setVersion` (l. 11-24).
- `BaseAggregateRoot[ID]` (l. 28-33). `NewBaseAggregateRoot(kind, id)`: `kind == ""` → `ErrInvalidIdentity` «aggregate kind must not be empty»; después valida el id (l. 36-45).
- `AggregateType`, `Version`, `IsNew` (versión 0), `Raise(evt)` (ignora nil, l. 57-61), `NewEventMeta()` (tipo, `ID().String()`, `version+1`, l. 65-71), `PendingEvents()` (devuelve copia, l. 74-76), `ClearEvents()`.
- `MarkPersisted(agg, version)`: función pública reservada a repositorios, única vía de escribir la versión (l. 86-88).

**`identifier.go`**
- `Identifier`: `comparable` + `IsZero() bool` + `String() string` (l. 22-28). Los ids tipados se declaran incrustando: `type PartyID struct{ domain.UUID }` (l. 20-21), con lo que heredan `IsZero`, `String`, `BaseUUID` y `MarshalText`.
- `UUIDBacked` (`BaseUUID() UUID`), `LongBacked` (`BaseLong() int64`), `DateBacked` (`BaseDate() (year, month, day)`) (l. 33-48).
- `UUID [16]byte` (l. 52). `NewUUID()`: versión 7 con contador monótono de 12 bits bajo un mutex global; usa `time.Now()` del sistema, **no** el reloj del dominio; 8 bytes de `crypto/rand`; al agotar el contador avanza el milisegundo (l. 65-90).
- `ParseUUID(s)`: quita un `{` inicial y un `}` final por separado; acepta 36 caracteres con guiones en 8/13/18/23 o 32 hexadecimales; mayúsculas admitidas; error `ErrInvalidIdentity` «malformed uuid "…"» (l. 93-110). `MustParseUUID` (pánico). `UUIDFromBytes(b)` (exige 16; «uuid requires 16 bytes, got N», l. 122-129).
- `IsZero`, `BaseUUID`, `Bytes()` (copia), `String()` (8-4-4-4-12 en minúsculas), `MarshalText`/`UnmarshalText` (l. 132-166).
- `LongID int64`: `IsZero` (0), `BaseLong`, `String` (decimal) (l. 170-179).

**`errors.go`**
- Ocho centinelas (l. 12-30): `ErrNotFound` «not found», `ErrConflict` «conflict», `ErrValidation` «validation failed», `ErrRuleViolation` «business rule violated», `ErrUnauthorized` «unauthorized», `ErrForbidden` «forbidden», `ErrInvalidIdentity` «invalid identity», `ErrUnsupported` «unsupported». Los cuatro últimos no tienen tipo propio: se usan envueltos con `fmt.Errorf("%w: …")`.
- `NotFoundError{Kind, ID}`; `NotFound(kind, id fmt.Stringer)`; mensaje `%s %q not found` (l. 33-44).
- `ConflictError{Kind, ID, ExpectedVersion int64, Reason}`; `Conflict(...)`; mensaje `%s %q conflict (expected version %d): %s` (l. 47-62).
- `FieldError{Field, Code, Message}` con etiquetas JSON `field`, `code`, `message` (l. 65-69). `ValidationError{Errors []FieldError}`; mensaje `"validation failed: " + "campo: mensaje"` unidos por `"; "` (l. 72-83).
- `RuleViolationError{Code, Message}`; `Violation(code, message)`; mensaje `código: mensaje` (l. 86-97).
- `Validation` (acumulador, patrón notificación): `Add`, `Require(ok, …) bool`, `Merge(prefix, err)` (aplana un `ValidationError` anteponiendo `prefix.`; cualquier otro error entra bajo `prefix` con código `invalid` y su texto), `HasErrors`, `Err()` (nil si vacío; copia la lista) (l. 104-149).
- La coincidencia es siempre con `errors.Is`, que recorre envolturas y `errors.Join` (l. 9-11; prueba en `domain_test.go:199`).

**`event.go`**: `Event` (`EventType() string`, `Meta() EventMeta`, l. 15-20). `EventMeta{EventID, OccurredAt, AggregateType, AggregateID, AggregateVersion}` con JSON `eventId`, `occurredAt` y los tres últimos `omitempty` (l. 23-29). Los eventos concretos incrustan `EventMeta`, así que en JSON sus campos quedan al mismo nivel que la carga (l. 8-14). `NewEventMeta()`: id `NewUUID().String()` y `Now()` (l. 36-38); deja vacíos los tres campos del agregado, que es un valor legítimo.

**`clock.go`**: `Clock` (`Now() time.Time`); reloj global en `atomic.Value`; `Now()` devuelve UTC; `SetClock(c)` devuelve la función que restaura el anterior y con nil vuelve al reloj del sistema (l. 9-35).

**`envelope.go`**: `ClipBytes(s, n)` recorta a n **bytes UTF-8** sin partir una runa (l. 10-18). `MaxEnvelopeKey = 64`. `EnvelopeKey(id)`: vacío → `"no-id:" + NewUUID()`; hasta 64 bytes → tal cual; más → SHA-256 en hexadecimal (l. 28-37).

**`factory.go`**: `Factory[T, P]` (`Create(ctx, params) (T, error)`) y el adaptador `FactoryFunc` (l. 9-19).

**`page.go`**: `DefaultPageSize = 20`, `MaxPageSize = 1000`. `PageRequest[T]{Number, Size, Sort []spec.Order[T]}` con campos públicos (se puede construir sin normalizar); `NewPageRequest` normaliza; `Normalize()` (número < 1 → 1; tamaño ≤ 0 → 20; > 1000 → 1000); `Offset()` satura en `math.MaxInt` (l. 16-49). `Page[T]{Items, Total int64, Number, Size, TotalPages}`; `NewPage` (tamaño ≤ 0 → 20; items nil → vacío; `TotalPages = (total+size-1)/size`); `MapPage` (l. 52-84).

**`repository.go`**: `ReadRepository[ID, T AggregateRoot[ID]]`: `Get`, `Find(ctx, s, order...)`, `FindPage`, `Count`, `Exists`; contrato en l. 11-17 (lo ejecuta el almacén; lo no traducible falla con `ErrUnsupported`; especificación nil = todos; `Get` da `ErrNotFound`). `WriteRepository`: `Save`, `Delete`; contrato en l. 37-47 (inserta con versión 0, concurrencia optimista con `ErrConflict`, se une a la unidad de trabajo presente en `ctx`, nunca despacha eventos). `Repository` = ambos. `UnitOfWork.Do(ctx, fn func(ctx) error) error`: transacción ligada al contexto que recibe `fn`; commit con nil, rollback con error o pánico; las anidadas se unen a la exterior (l. 59-65). Adaptador `UnitOfWorkFunc`.

**`validator.go`**: `Validator[T]` (`Validate(candidate) error`), `ValidatorFunc`, `ValidateAll(candidate, validators...)`: junta los `*ValidationError` (comprobados con aserción de tipo directa, l. 26) y devuelve tal cual el primer error de otra clase (l. 19-32).

**`value_object.go`**: sólo documentación del patrón y la interfaz `Equaler[T]` (`Equal(other T) bool`, l. 25-27), que nadie implementa ni usa en `pkg/` (`grep "Equaler\b"`: sólo su definición).

### 1.4 Paquete `domain/spec`

**`expr.go`**
- `Expr`: interfaz cerrada por método no exportado (l. 15-17). Nodos: `Compare{Field, Op, Value any}` (para `OpIn`/`OpNotIn` el valor es `[]any`; para `OpIsNull`/`OpIsNotNull` es nil, l. 56-63), `AndExpr{Exprs}` (vacío = cierto), `OrExpr{Exprs}` (vacío = falso), `NotExpr{Expr}`, `Const{Value bool}`, `AnyExpr{Collection, Where}`, `CustomExpr{Name, Args []any}` (l. 59-90).
- `Op uint8` con 15 operadores desde 1 y `String()`: `=`, `<>`, `>`, `>=`, `<`, `<=`, `IN`, `NOT IN`, `IS NULL`, `IS NOT NULL`, `CONTAINS`, `STARTS WITH`, `ENDS WITH`, `EQUALS IGNORE CASE`, `CONTAINS IGNORE CASE` (l. 20-54).
- `Walk(e, fn)`: en profundidad; si `fn` devuelve falso no baja; nil no hace nada (l. 102-120).
- `Format(e)`: nil → `TRUE`; `Const` → `TRUE`/`FALSE`; `Compare` → `campo OP valor` con el valor en `%#v` (sintaxis de Go) salvo en los dos operadores de nulo; listas `(a AND b)`; `NOT (…)`; `ANY col (…)`; `CustomExpr` → nombre + `%v` de los argumentos (l. 123-178). Comprobado (Go): `%#v` da `true`, `"x"`, `120.5`, `[]interface {}{"a", 1}` y, para un instante, `time.Date(2026, time.May, 1, …)`.

**`spec.go`**
- `Specification[T]` (`IsSatisfiedBy`, `Expr`, l. 22-27). `Spec[T]` inmutable; **su valor cero lo selecciona todo** (l. 29-33, 52-65).
- `New(expr, eval)`, `All()`, `None()`, `From(s)` (nil → `All`), `Custom(name, eval, args...)`.
- `And(specs...)`: salta los nil, descarta `TRUE`, un `FALSE` pliega a `None`, aplana los `AndExpr` anidados; con 0 partes da `All` y con 1 devuelve esa parte (l. 93-131). `Or` es simétrico (l. 134-172). `Not`: pliega constantes y cancela la doble negación (l. 175-188). Métodos `And`, `Or`, `Not` de `Spec`.

**`field.go`** (operaciones exactas de cada tipo; las que faltan, faltan en Go)

| Tipo (constructor) | Operaciones |
|---|---|
| `Field[T, V comparable]` (`Comparable`) | `Name`, `Value`, `Eq`, `Ne`, `In` (vacío: nada), `NotIn` (vacío: todo) |
| `OrderedField[T, V cmp.Ordered]` (`Ordered`), incrusta `Field` | + `Gt`, `Ge`, `Lt`, `Le`, `Between` (cerrado), `Asc`, `Desc`; compara con `cmp.Compare` |
| `CompareField[T, V any]` (`OrderedBy(name, get, compare)`) | `Name`, `Eq`, `Ne`, `Gt`, `Ge`, `Lt`, `Le`, `Between`, `Asc`, `Desc`; igualdad = `compare == 0`; sin `Value` ni `In` |
| `TextField[T]` (`Text`), incrusta `OrderedField[T, string]` | + `Contains`, `StartsWith`, `EndsWith`, `EqualFold`, `ContainsFold` (pasa ambos a minúsculas) |
| `TimeField[T]` (`Time`) | `Name`, `Eq`, `After`, `AtOrAfter`, `Before`, `AtOrBefore`, `Between`, `Asc`, `Desc` (instantes, independiente de la zona) |
| `OptionalField[T, V]` (`Optional`, accesor `*V`) | `Name`, `IsNull`, `IsNotNull`, `Eq`, `In`; el nulo nunca coincide |
| `CollectionField[T, C]` (`Collection`, accesor `[]C`) | `Name`, `Any(where)` (where nil: no vacía), `None(where)`, `IsEmpty` |
| `OptionalTimeField[T]` (`OptionalTime`, accesor `*time.Time`) | `Name`, `IsNull`, `IsNotNull`, `After`, `AtOrAfter`, `Before`, `AtOrBefore` |

**`order.go`**: `Order[T]{Field, Desc}` con comparador privado; `Compare(a, b)` da 0 si no hay comparador (un `Order` construido a mano sólo con nombre es válido) e invierte con `Desc`; `CompareAll(orders, a, b)` (l. 5-34).

### 1.5 Paquete `domain/vocab`

Convenciones del paquete (`doc.go:9-15`): los constructores validan y normalizan y devuelven un `*ValidationError` con un error de campo; `Must*` entra en pánico; valores inmutables; **el valor cero significa ausente** (`IsZero`); los tipos de un solo valor son `TextMarshaler`. Ayudantes: `invalid(field, code, message)` (`doc.go:23-27`) y `quote(s)` = comillas dobles sin escapar (`decimal.go:57`).

| Fichero | Tipos y operaciones | Semántica y errores (campo/código) |
|---|---|---|
| `actor.go` | `Actor{PartyID UUID, Name}` (campos públicos), `SystemActor = Actor{Name:"System"}`, `NewActor`, `IsSystem`, `IsZero`, `String` | `NewActor` recorta el nombre y acumula `partyId/required` y `name/required`; `IsSystem` = id nulo; `String` = `Name (id)` o sólo el nombre |
| `checksums.go` | `CheckDigitKeys()`, `ValidCheckDigit(key, number) (valid, known)`, `NormalizeDocumentNumber` | 13 claves (`ES_DNI_MOD23`, `ES_NIE_MOD23`, `ES_CIF`, `ES_NIF`, `ES_NSS_MOD97`, `PT_NIF_MOD11`, `IT_CF`, `FR_SPI_MOD511`, `DE_IDNR`, `NL_BSN_MOD11`, `BE_NN_MOD97`, `EL_AFM_MOD11`, `HR_OIB_ISO7064`, l. 12-26); el orden de `CheckDigitKeys` no está definido (recorre un mapa); la normalización quita espacio, `-`, `.`, `/`, `+` y pasa a mayúsculas |
| `country.go` | `CountryCode`, `Spain`, `NewCountryCode`, `MustCountryCode`, `String`, `IsZero`, texto | Recorta y pasa a mayúsculas; lista cerrada ISO 3166-1 (l. 11-17); `country/iso3166` con el texto original entre comillas |
| `currency.go` | `CurrencyCode`, `EUR`, `USD`, `GBP`, `NewCurrencyCode`, `Must…`, `String`, `IsZero`, `MinorUnits() int32`, texto | Lista ISO 4217 (l. 16-21); `currency/iso4217`; unidades menores: 3 para BHD IQD JOD KWD LYD OMR TND, 4 para CLF UYW, 0 para 16 monedas (l. 24-29), 2 el resto |
| `date.go` | `Date{year, month, day}`, `NewDate`, `MustDate`, `ParseDate`, `DateOf(t)`, `Today(loc)`, `Year`, `Month`, `Day`, `IsZero`, `Time(loc)`, `BaseTime`, `BaseDate`, `AddDays`, `AddMonths`, `Weekday`, `DaysUntil`, `Compare`, `Before`, `After`, `CompareDates`, `String`, texto | `NewDate`: fecha real y año 1..9999, `date/calendar` «%04d-%02d-%02d is not a valid date»; `ParseDate`: `date/format` «expected YYYY-MM-DD, got "…"»; `ParseDate`, `DateOf` y `AddDays` **no** pasan por el rango de `NewDate` (l. 39-51, 89); `AddMonths` ajusta al fin de mes (l. 93-97); `Today(nil)` = UTC con el reloj del dominio |
| `decimal.go` | `Decimal = decimal.Decimal` (alias), `ParseDecimal`, `MustDecimal`, `DecimalFromInt`, `StringMinPlaces`, `CompareDecimal` | Sólo la forma `^[+-]?(\d+(\.\d*)?\|\.\d+)$` tras recortar: sin exponente; error con campo vacío y código `decimal` |
| `email.go` | `Email`, `NewEmail`, `MustEmail`, `String`, `IsZero`, `LocalPart`, `Domain`, texto | Recorta; `email/required`; más de 254 caracteres → `email/length`; `net/mail.ParseAddress` debe devolver la misma cadena sin nombre; parte local ≤ 64 bytes; dominio con ≥ 2 etiquetas no vacías, ≤ 63 bytes, sin guion al principio o al final; `email/format`; se guarda en minúsculas |
| `fact.go` | `FactReference{FactID, TypeCode}`, `NewFactReference`, `IsZero`, `String` | Código recortado y en mayúsculas; acumula `factId/required`, `factTypeCode/required`, `factTypeCode/length` (> 50 bytes); `String` = `TYPE:id` |
| `iban.go` | `IBAN`, `NewIBAN`, `String`, `IsZero`, `Country() string`, `Formatted`, texto | Quita todo espacio, mayúsculas; 15..34, 2 letras + 2 dígitos + alfanumérico → `iban/format`; módulo 97 → `iban/check_digit`; `Formatted` en grupos de 4 |
| `identification.go` | `DocumentKind` (tipo cadena **abierto** con 6 constantes: `national_id`, `resident_card`, `tax_id`, `passport`, `social_security`, `other`), `Identification{Kind, Country, Number}`, `DocumentRule func(string) string`, `RegisterDocumentRule`, `NewIdentification`, `IsZero`, `String` | Normaliza (recorta, quita espacio, `-`, `.`, mayúsculas; no quita `/` ni `+`); país ausente → `country/required`; regla por país/tipo en un registro global mutable no seguro para concurrencia (l. 33-41); sin regla, genérica de 3..20 alfanuméricos (pasaporte 5..20); el **código del error es el tipo de documento** (l. 62); reglas españolas `esDNI`, `esNIE`, `esCIF`, `esNIF`, `esNSS` con sus mensajes (l. 110-208); `String` = `ES/tax_id:B12345674` |
| `language.go` | `LanguageCode`, `NewLanguageCode`, `String`, `IsZero` | Minúsculas; lista ISO 639-1; `language/iso639`. No tiene `Must…` ni serialización de texto |
| `money.go` | `Money{amount, currency}`, `ErrCurrencyMismatch = "money.currency_mismatch"`, `NewMoney`, `MustMoney(amount, currency string)`, `Zero(currency)`, `Amount`, `Currency`, `IsZero` (sin moneda), `IsZeroAmount`, `IsNegative`, `Add`, `Sub`, `Mul(factor)`, `Neg`, `Round`, `Cmp`, `Equal`, `Allocate(ratios...)`, `String`, JSON | `currency/required`; mezclar monedas = violación de regla «cannot combine EUR and USD»; `Round` a las unidades menores con el medio alejándose de cero; `Equal` = misma moneda e importe numéricamente igual; `Allocate`: `ratios/range` si alguno es negativo, `ratios/required` si no hay o suman 0, reparte el resto unidad a unidad desde la primera parte con ratio distinto de 0 (l. 106-139); `String` = importe con los decimales de la moneda + espacio + código; JSON `{"amount":"12.5","currency":"EUR"}` |
| `name.go` | `NameMaxLength = 200`, `Name`, `NewName`, `MustName`, `String`, `IsZero`, `EqualFold`, texto, `CapitalizeWords` | Colapsa espacios; en este orden `name/required`, `name/length` (> 200 caracteres), `name/format` (caracteres de control); `CapitalizeWords`: 15 partículas en minúscula salvo al principio; palabra toda en mayúsculas o toda en minúsculas se normaliza; conserva mayúsculas internas (l. 67-91) |
| `percentage.go` | `Percentage{points}`, `NewPercentage`, `PercentageFromFraction`, `MustPercentage`, `Points`, `Fraction`, `Within(lo, hi)`, `Of(m)`, `AddTo(m)`, `Equal`, `ChainedDiscount(discounts...)`, `String` (`21%`), texto | Sin límite 0–100; `Fraction` = puntos / 100 con `Div` |
| `period.go` | `ValidPeriod{from, to *time.Time}`, `NewValidPeriod(from, to)`, `OpenPeriodFrom`, `OpenPeriodNow`, `PeriodBetweenDates(first, last, loc)`, `From`, `To() (t, cerrado)`, `IsZero`, `IsOpenEnded`, `IsEmpty`, `IsActiveAt`, `IsActive`, `HasExpiredAt`, `HasExpired`, `Duration() (d, cerrado)`, `Overlaps`, `CloseAt`, `Equal`, JSON `{"from","to"}` | Semiabierto `[from, to)`; `from/required`; `to/range` «end must not be before start»; el periodo vacío `[t, t)` es válido, nunca está en vigor y no se solapa con nada (l. 17-21, 85, 110-117); `PeriodBetweenDates`: `to/range` «last day must not be before the first» |
| `phone.go` | `Phone{callingCode, national}`, `NewPhone`, `NewPhoneWithDefault(s, cc)`, `MustPhone`, `CallingCode`, `NationalNumber`, `IsZero`, `String` (E.164), `Formatted` (`+34 600111222`), texto | Tabla de prefijos E.164 libre de prefijos (l. 16-23); `+` o `00`; ignora espacio, `.`, `-`, `(`, `)`; errores `phone/required`, `phone/format`, `phone/calling_code`, `phone/length` (nacional < 4 o total > 15) |
| `premises.go` | `MaxPremisesPiece = 10`, `Premises{Number, Qualifier, Block, Portal, Staircase, Floor, Door}` (públicos, todos opcionales), `IsZero`, `Normalized(prefix)`, `String` | `Normalized` colapsa espacios y acumula `<prefix.>campo/length` «too long»; nombres de campo `number`, `numberQualifier`, `block`, `portal`, `staircase`, `floor`, `door`; `String` a la española con `bloque`, `portal`, `escalera`, `planta`, `puerta` |
| `regulation.go` | `RegionCode`, `NewRegionCode`, `MustRegionCode`, `Country()`, `String`, `IsZero`, texto; `RegulationSource{Name, Description, Countries, Regions, InternalPolicy, Justification}`, `NewRegulationSource(name, countries, regions, internalPolicy, justification)`, `AppliesIn`, `AppliesInRegion` | Región: mayúsculas, país válido + `-` + 1..3 alfanuméricos; `region/iso3166_2`. Origen: `name/required`, `justification/required` si es política interna, `regions/scope` si una región queda fuera de los países dados. **El constructor no recibe ni fija `Description`** (l. 76-92): en Go sólo se rellena con un literal |
| `tag.go` | `Tag`, `NewTag`, `String`, `IsZero`, texto; `TagSet`, `NewTagSet(labels...)`, `TagSetOf(tags...)`, `Tags`, `Len`, `Contains`, `With`, `Without`, `Equal`, `String` (`a, b, c`) | Etiqueta: minúsculas, espacios simples, 1..50 caracteres, empieza por letra o dígito y sigue con letra, dígito, espacio, `-`, `_`, `.`; `tag/required`, `tag/length`, `tag/format`. Conjunto ordenado y sin repetidos; puede estar vacío; `NewTagSet` devuelve **sólo el primer error** aunque el comentario diga «todas» (l. 56, 68-70) |
| `text.go` | `DescriptionMaxLength = 200`, `RemarkMaxLength = 1000`, `Description` (`NewDescription`, `MustDescription`), `Remark` (`NewRemark`), `String`, `IsZero`, texto | `freeText`: colapsa espacios; `<campo>/required` «… is required», `/length` «… is too long», `/format` «… must not contain control characters» |
| `url.go` | `URL`, `NewURL`, `MustURL`, `String`, `IsZero`, `Parsed() *url.URL`, texto | Recorta; `net/url.Parse`; exige absoluta, con host y esquema http o https; pasa a minúsculas esquema y host; guarda `u.String()` (forma reescapada); `url/format` «an absolute http(s) URL is required, got "…"» |

Serialización: todos los `UnmarshalText` tratan el texto vacío como ausente, **salvo** `Tag` (`tag.go:45-51`) y `Percentage`; `LanguageCode`, `Actor`, `FactReference`, `Identification` y `Premises` no tienen serialización propia.

### 1.6 Paquete `domain/traits`

- `traits.go`: interfaces `Named` (`Name() vocab.Name`), `Describable`, `Commentable` (`Remark()`), `Regulated` (`RegulationSource()`, `ValidPeriod()`). El comentario del paquete fija que un rasgo «nunca lanza eventos ni lee el contexto ambiente» (l. 16-19).
- `activation.go`: `Activatable` (`IsActive`); `Activation` (el valor cero es **activo**), `RestoredActivation(active)`, `IsActive`, `Activate() bool`, `Deactivate() bool` (dicen si hubo cambio).
- `validity.go`: `Temporal` (`ValidPeriod()`); `Validity`, `NewValidity(p)`, `ValidPeriod`, `IsValidAt(t)`, `IsCurrentlyValid`, `HasExpired`, `ExpiresWithin(d)` (cerrado, fin > ahora y fin ≤ ahora + d, l. 39-43), `ExpireAt(t) (cambió, error)` (mismo fin: sin cambio; anterior al inicio: error de validación), `Reopen() bool`.
- `audit.go`: `AuditStamp{CreatedAt, CreatedBy, ModifiedAt, ModifiedBy}` (los dos últimos `omitzero`); `Auditable` **sellada** (`AuditStamp()` + `stamp` no exportado); `Audited`, `RestoredAudit`, `AuditStamp`, `CreatedAt`, `CreatedBy`, `ModifiedAt`, `ModifiedBy`; `Stamp(x, actor, at)`: el primer sello es la creación y los siguientes la modificación, en UTC (l. 51-61). `Snapshotter` (`AuditSnapshot() map[string]any`), `FieldChange{Field, Old, New}`, `Diff(before, after)` ordenado por nombre de campo y que admite mapas nil (l. 79-95).
- `helpers.go`: `equalValue` (privada): nil sólo iguala a nil; si el valor tiene método `Equal`, lo usa por reflexión; si ambos tipos son comparables, `==`; si no, compara su texto (l. 12-27). `TestMarked` (`IsTest`), `TestFlag`, `RestoredTestFlag`, `IsTest`, `MarkAsTest`, `UnmarkAsTest`, `SetTest`.

### 1.7 Semántica observable comprobada (Go frente a JDK 25)

| Asunto | Go (comprobado) | JDK 25 (comprobado) | Consecuencia para el porte |
|---|---|---|---|
| Texto de un decimal | `12.50` → `12.5`; `1000` → `1000`; `-0.0` → `0` | `stripTrailingZeros().toPlainString()` da lo mismo; `toString()` da `1E+3` | Nunca `toString()` |
| Redondeo | `Round(2)`: 2.675 → 2.68, -2.675 → -2.68; `StringFixed(2)` de -0.001 → `0.00` | `setScale(n, HALF_UP)` da lo mismo en los cinco casos | Equivalencia confirmada |
| División | 1/3 → `0.3333333333333333`, 2/3 → `…6667`, -2/3 → `-…6667`, 21/100 → `0.21` | `divide(b, 16, HALF_UP)` + quitar ceros da lo mismo; `divide(b)` lanza `ArithmeticException` | Siempre con escala 16 |
| Igualdad | `Equal(10.0, 10.00)` cierto | `equals` falso, `compareTo` 0; un `record` con `BigDecimal` hereda el `equals` sensible a la escala; el `hashCode` tras `stripTrailingZeros` coincide (también 0 y 0.00) | `Money` y `Percentage` redefinen `equals`/`hashCode` |
| Parte entera | `IntPart()` de 99999999999999999999999999 → `-2537764290115403777`; de -1.9 → -1 | `longValue()` da exactamente lo mismo; `longValueExact()` lanza | `longValue()` reproduce a Go también en el desbordamiento (corrige la previsión de divergencia: sólo la habría con `longValueExact`) |
| Análisis de decimales | acepta `5.`, `.5`, `+5` | `new BigDecimal` acepta las tres; `\d` no casa dígitos no ASCII | La expresión regular sirve tal cual |
| Espacio en blanco | `TrimSpace`/`Fields` tratan U+0085 y U+00A0 como espacio y no U+001C..001F | `isWhitespace` falso para U+0085, U+00A0, U+2007, U+202F y cierto para U+001C; `\s` no casa U+00A0 ni U+0085; `strip()` no quita U+00A0 | Un ayudante único que reproduzca `unicode.IsSpace` |
| Mayúsculas y minúsculas | `ToUpper("ß")` = `ß`; `ToLower("İ")` = `i`; sigma final → `σ` | `toUpperCase(ROOT)` de `ß` = `SS`; `İ` en minúsculas son 2 caracteres; sigma final → `ς`; la configuración regional por defecto de esta máquina es `es_ES` | Go aplica la correspondencia simple runa a runa: en Java, `Character.toUpperCase(int)`/`toLowerCase(int)` por punto de código, nunca la variante sin `Locale` |
| Comparar sin mayúsculas | `EqualFold("İ","i")` falso; `k`/K kelvin cierto | `equalsIgnoreCase("İ","i")` cierto; kelvin cierto | Divergencia en bordes; se anota o se reproduce |
| Caracteres de control | `unicode.IsControl(U+0085)` cierto | `Character.isISOControl` cierto | Equivalentes |
| UUID | — | `java.util.UUID.fromString("1-2-3-4-5")` se acepta; 32 hexadecimales y llaves se rechazan; `compareTo` con signo contradice el orden del texto; `randomUUID` es v4; no hay fábrica v7 | Confirma el tipo propio |
| Fechas | `time.Parse` acepta `0000-01-01` y rechaza `10000-01-01`, `+2025-12-24`, `2025-2-3`, `2025-02-30`; `AddDate` pasa de 9999-12-31 a año 10000 | `LocalDate.parse` acepta `+10000-01-01` y `0000-01-01`; `plusMonths` ajusta igual (2024-02-29, 2025-02-28); `plusDays` da `+10000-01-01` | Guarda de formato de cuatro dígitos; el borde del año 0 y del 10000 es divergencia o se reproduce |
| URL | acepta y reescapa espacio, comillas, `<>`, `\|^{}` y no ASCII en la ruta (`/a b` → `/a%20b`, `/Á` → `/%C3%81`); deja la consulta **sin tocar** (`?q=a b`, `?x=ñ`); host no ASCII admitido; rechaza `%zz`, espacio en el host y caracteres de control; `http://` y `http:///path` dan host vacío | `new URI` lanza con espacio, comillas y `\|^{}` en ruta o consulta; no pasa nada a minúsculas; con host no ASCII o con `_` devuelve `getHost() == null`; `http://` lanza | `java.net.URI` no sirve ni para validar ni para normalizar; además una salida de Go como `https://example.com/?q=a b` no es analizable por `URI`, lo que afecta a `parsed()` |
| Correo | `ParseAddress` acepta `a@b`, `ñ@x.com`, `a@ñ.com`, `a@x_y.com`, `a@[1.2.3.4]` y todo el conjunto `atext`; rechaza `a..b@`, `.a@`, `a.@`, `a@x.com.`, comentarios y `a b@`; las formas entrecomilladas, con ángulos o con nombre no devuelven la misma cadena | El JDK no trae analizador de RFC 5322 | La gramática efectiva de `NewEmail` es «dot-atom @ dot-atom o literal de dominio», más las reglas de `validDomain`; `a@[1.2.3.4]` **se acepta** (sus etiquetas `[1`, `2`, `3`, `4]` pasan). Hay que escribir el validador y contrastarlo con una tabla |
| `%q` | `"a\"b\nñ\x00"` (escapa al estilo de Go) | — | Los mensajes de `NotFound` y `Conflict` coinciden con comillas simples salvo cuando el id trae comillas o caracteres de control |
| Otros | — | `ScopedValue` funciona sin `--enable-preview`; `Clock.systemUTC()` es `InstantSource` | Datos para §2.1 y para el reloj |

Trampas de representación que no dependen de una prueba:
- **Longitudes.** `len(s)` cuenta bytes UTF-8 (`envelope.go:11,32`, `email.go:29,41`, `fact.go:23`, reglas de documentos e IBAN) y `utf8.RuneCountInString` cuenta puntos de código (`name.go:24`, `text.go:93`, `tag.go:20`, `email.go:20`, `premises.go:41`). `String.length()` de Java cuenta unidades UTF-16 y no equivale a ninguna de las dos.
- **Orden de cadenas.** `strings.Compare` y `cmp.Compare` ordenan por bytes, que es el orden de puntos de código (`tag.go:77,89`, `helpers.go:30`, `field.go:72,101`); `String.compareTo` ordena por unidades UTF-16 y difiere con caracteres suplementarios.
- **Coma flotante en `spec`.** `Field.Eq` usa `==` (NaN distinto de sí mismo, -0 igual a +0) y `cmp.Compare` pone NaN por debajo de todo; `Double.equals` y `Double.compare` hacen lo contrario en los tres casos (documentación de `java.lang.Double`; no ejecutado).
- **Entero de `Offset`.** `int` de Go tiene 64 bits aquí (`math.MaxInt` = 9223372036854775807, comprobado); el `int` de Java tiene 32.
- **Aritmética de `Allocate`.** `units * r / total` puede desbordar `int64` en silencio; `long` de Java desborda igual y también trunca hacia cero (JLS §15.17).
- **Estado global.** El reloj (`clock.go:17`), el contador de UUID (`identifier.go:54-58`) y el registro de reglas de documentos (`identification.go:33`).

### 1.8 Inventario de las pruebas de Go (40) y su porte

`grep -c '^func Test'`: `domain_test.go` 11, `spec/spec_test.go` 4, `traits/traits_test.go` 5, `vocab/vocab_test.go` 19, `vocab/premises_test.go` 1.

**`domain_test.go`** (accesorios: `PartyID`, `OrderID`, `InvoiceNo`, un `Money` de prueba, los agregados `Account` y `Order`, el evento `Deposited`, `fixedClock`)

| Prueba (línea) | Qué comprueba | Para portarla |
|---|---|---|
| `TestUUID_FormatParseAndVersion` (66) | v7 y variante por bytes (`u[6]>>4`, `u[8]>>6`); ida y vuelta de las tres formas; `not-a-uuid` → `ErrInvalidIdentity` | Directa; lee bytes del UUID |
| `TestUUID_IsMonotonic` (82) | 10.000 UUID con texto estrictamente creciente | Directa |
| `TestTypedIdentifiers` (93) | Ida y vuelta **JSON** de un id tipado; `UUIDBacked`/`LongBacked`; `InvoiceNo{42}.String()`, cero | La parte JSON no es portable sin Jackson: línea «pendiente de la capa de serialización»; se porta la ida y vuelta por texto |
| `TestEntity_RejectsZeroIdentityAndComparesByTypeAndID` (110) | id cero rechazado; `SameIdentity` con igual, distinto, nil y nil tipado | Directa; el «nil tipado» no existe en Java (línea) |
| `TestAggregate_EventsVersionAndMetadata` (127) | Reloj fijo; estado nuevo; violación de regla; metadatos del evento; `MarkPersisted`; versión siguiente | Directa |
| `TestAggregateRoot_TypeSafety` (166) | Garantía de compilación | Queda como prueba de que compila, o línea |
| `TestValidation_AccumulatesAndMerges` (173) | Dos errores de campo; `Merge` con prefijo y con un error que no es de validación (`note`, código `invalid`); validación vacía | Directa; `Merge` recibe un error cualquiera, que en Java es una excepción |
| `TestErrors_MatchSentinels` (192) | Cada tipo coincide con su centinela, también dentro de `errors.Join` | El caso de `errors.Join` depende de cómo se resuelva la búsqueda en la cadena de causas (§2.2) |
| `TestPage` (208) | `Normalize`, `Offset` (saturación en `math.MaxInt`, 40), `NewPage`, `MapPage` | Los literales `math.MaxInt` dependen del tipo entero elegido |
| `TestFactoryFunc` (232) | El adaptador de función | En Java es una lambda |
| `TestValidators` (244) | `ValidateAll`: sin errores, errores juntados, violación devuelta tal cual | Directa |

**`spec/spec_test.go`** (accesorios `order` y `line` con ocho campos declarados)

| Prueba (línea) | Qué comprueba | Para portarla |
|---|---|---|
| `TestFields_EvaluateInMemory` (35) | 29 casos en tabla y la semántica del opcional nulo | Dos casos necesitan decisión: «zero spec» (`spec.Spec[order]{}`) y «any nil» (`lines.Any(nil)`); «time eq other zone» es trivial con `Instant` |
| `TestComposition_BuildsFlatTranslatableTrees` (88) | AND aplanado de 3 hijos; pliegues; doble negación; nodo `ANY`; `Walk` visita 4 comparaciones; `Format` = `(paid = true AND coupon IS NULL)` | Directa; fija el texto de `Format` para un booleano |
| `TestOrder_TypedComparison` (123) | `CompareAll` con `Desc`; campos de un `Order` | Directa |
| `TestOptionalTime` (134) | El nulo nunca cumple una comparación | Directa |

**`traits/traits_test.go`** (accesorio `contract`, que incrusta los cuatro rasgos y tiene `amount` y `tags`)

| Prueba (línea) | Qué comprueba | Para portarla |
|---|---|---|
| `TestActivation` (39) | El valor cero es activo; sólo las transiciones reales informan | Directa; `var c contract` deja además una `Validity` cero, que en Java no existirá |
| `TestValidity` (55) | `ExpireAt`, mismo fin, `ExpiresWithin` con reloj fijo, error antes del inicio, `Reopen` | Directa |
| `TestAuditStamp` (80) | Primer sello = creación; siguientes = modificación; `Location() == time.UTC`; restaurar | La comprobación de zona no aplica a `Instant` (línea) |
| `TestDiff` (100) | `10.0` y `10.00` no son un cambio; orden por campo; diferencias de creación y de borrado con mapas nil | Directa; decide qué es un mapa nil |
| `TestTestFlag` (118) | Marcar, restaurar, `SetTest` | Directa |

**`vocab/vocab_test.go`** y **`premises_test.go`**

| Prueba (línea) | Qué comprueba | Para portarla |
|---|---|---|
| `TestName` (21) | Normalización; igualdad por texto; `EqualFold`; inválidos (vacío, espacios, `\x00`, 201 bytes nulos); 5 casos de `CapitalizeWords` | Directa |
| `TestEmail` (48) | Normalización, partes, 6 inválidos | Directa |
| `TestPhone` (63) | 5 números, prefijo por defecto, 5 inválidos | Directa |
| `TestURL` (86) | `HTTPS://Example.com/Path?q=1` → `https://example.com/Path?q=1`; host; 4 inválidos | Directa; `Parsed().Host` pasa a un accesor de `URI` |
| `TestCountryAndCurrency` (97) | Normalización, `XX`, unidades menores de JPY, EUR, KWD, `ABC` | Directa |
| `TestMoney` (110) | Suma; monedas mezcladas; `2.675` → `2.68 EUR`; `1234.5 JPY` → `1235 JPY`; reparto `100.00` en 3 (`33.34`, `33.33`); reparto negativo; **JSON** `{"amount":"12.5","currency":"EUR"}` e ida y vuelta | JSON pendiente de la capa de serialización; el resto, directa |
| `TestChainedDiscount` (155) | `14.5`, `18.84375`, `0`, `100` | Directa |
| `TestStringMinPlaces` (167) | 6 casos | Directa |
| `TestPercentage` (175) | `Of`, `AddTo`, `Within`, fracción | Directa |
| `TestDate` (193) | `AddMonths`, `AddDays`, `DaysUntil`, fecha inválida, `ParseDate`, `Weekday`, **JSON**, `Today` con reloj fijo en UTC y en Europe/Madrid | JSON pendiente; el resto, directa (la zona sale de la base de datos de zonas del JDK) |
| `TestValidPeriod` (220) | Semiabierto, consecutivos, fin antes del inicio, periodo vacío, solapes, `PeriodBetweenDates`, **JSON** ×2, reloj fijo | JSON pendiente; el resto, directa |
| `TestTags` (279) | Conjunto normalizado y ordenado, operaciones, conjunto vacío, `-bad` | Directa |
| `TestIdentification` (296) | 12 válidos y 6 inválidos españoles, normalización, regla genérica para PT | Directa |
| `TestActorAndFactReference` (345) | Actor del sistema, `NewActor`, id cero, `NewFactReference` | Directa; `domain.UUID{}` es el UUID nulo |
| `TestDescriptionAndRemark` (366) | Normalización, sin mínimo de 3, 201 runas, `var r vocab.Remark` cero | La última parte no aplica sin valor cero (línea: ausencia = `Optional.empty()`) |
| `TestRegionAndRegulation` (382) | Región, 4 inválidas, ámbito, política interna sin justificar, región fuera de país | `vocab.Description{}` pasa a ausencia |
| `TestCheckDigits` (402) | 10 algoritmos con válidos e inválidos, clave desconocida, FR | Directa |
| `TestIBAN` (448) | 4 válidos, forma, país, 4 inválidos | Directa |
| `TestParseDecimal_WithoutExponent` (470) | 6 válidos y 8 inválidos | Directa |
| `TestPremises` (11, `premises_test.go`) | Normalizar, texto, cero, pieza larga con su campo, diez caracteres caben | Directa |

**Funciones sin ninguna cobertura en Go** (`go tool cover -func`; cada paquete medido sólo con sus propias pruebas). Necesitan pruebas JUnit nuevas para el umbral y para la mutación:
- `domain`: `ClipBytes`, `EnvelopeKey`, los cuatro `Error()`, `MustParseUUID`, `UUIDFromBytes`, `BaseUUID`, `Bytes`, `BaseLong`, `NewPageRequest`, `UnitOfWorkFunc.Do`.
- `spec`: todo `CompareField` (10 operaciones), `Field.Name`/`Value`, `OrderedField.Lt`, `TimeField.AtOrAfter`/`Before`/`AtOrBefore`/`Between`/`Desc`, `OptionalField.IsNotNull`/`In`, los `Name()`, `New`.
- `traits`: `UnmarkAsTest`, `IsValidAt`.
- `vocab`: todos los `MarshalText`/`UnmarshalText` (pendientes de la capa de serialización) y, entre lo demás, `NewLanguageCode` y todo `LanguageCode`, `NewRemark`, `Money.Sub`/`Neg`/`Cmp`/`Amount`/`Currency`/`IsZeroAmount`/`IsNegative`, `Percentage.Points`/`String`, `Date.Year`/`Month`/`Day`/`After`/`BaseDate`/`CompareDates`, `OpenPeriodNow`, `Phone.Formatted`, `TagSet.With`/`Equal`, `Actor.String`, `FactReference.String`, `CheckDigitKeys`, `CompareDecimal`.

### 1.9 Convenciones Go↔Java

Ninguna está fijada (no existe `docs/correspondencias.md`). Las que esta tarea obliga a fijar son las tres del objetivo (§2.1 a §2.3), las tres contestadas por el asesor (§2.4) y las que el inventario saca a la luz (§2.5).

---

## 2. Fuentes, patrones y los puntos de diseño

### 2.1 Punto 1 — `context.Context`

**Hechos**
- En los cuatro paquetes `ctx` sólo aparece como primer parámetro de `Factory.Create` (`factory.go:10`), de los siete métodos de repositorio (`repository.go:20-32,49-50`) y de `UnitOfWork.Do` (`repository.go:64`). El dominio nunca lee nada de él.
- El contrato de `UnitOfWork` exige derivar contextos: la transacción va «ligada al contexto que recibe fn» y las anidadas se unen a la exterior (`repository.go:59-62`).
- Fuera del alcance, el contexto lleva valores con clave privada: actor, canal, procedencia de importación, correlación y causalidad (`pkg/application/context.go:34-109`), inquilino y organización (`pkg/distribution/context.go`), la transacción (`pkg/persistence/sqlrepo/db.go:149`, `pkg/persistence/memory/store.go:64`) y la traza (`pkg/trace/trace.go:183`). También lleva cancelación y plazos (`grep` de `ctx.Done`/`WithTimeout`/`WithCancel`: 16 ficheros no de prueba).
- Go eligió lo explícito a propósito: «El actor de la petición viaja en el contexto … en lugar del AsyncLocal ambiente de C#» (`vocab/actor.go:10-11`), y los rasgos nunca leen «el contexto ambiente» (`traits/traits.go:16-18`).
- Java 25 ofrece una alternativa ambiental: `ScopedValue`, que funciona sin opción de vista previa (comprobado).

**Patrones y fuentes**

| Patrón | Referencia | Encaja |
|---|---|---|
| Objeto de contexto inmutable con claves tipadas y derivación (`with(key, value)` devuelve otro contexto) | `io.grpc.Context` (`Context.Key<T>`, `withValue`); `io.opentelemetry.context.Context` (`ContextKey<T>`, `with`, `get`); `reactor.util.context.Context`; el propio paquete `context` de Go | Sí. Es la misma forma que Go y la única que cumple a la vez el contrato de `UnitOfWork` y la regla de «nada ambiental». Sólo como patrón: ninguno entra como dependencia |
| `ScopedValue` | JEP 506 y Javadoc de `java.lang.ScopedValue` | No como convención. Es estado ambiental: la firma deja de decir de qué depende el método, y sólo se propaga a hilos creados con concurrencia estructurada, no a un `ExecutorService` ni a `CompletableFuture`. Cambiaría la forma de todas las operaciones con `ctx` |
| `ThreadLocal` | Javadoc | No: mutable, con fugas en grupos de hilos, y es justo el modelo que Go abandonó |

**Opinión.** El análisis no demuestra nada mejor que el objeto explícito como primer parámetro. Propongo un tipo propio `Context` en el paquete raíz del dominio (es quien lo usa y el dominio sólo puede depender del JDK), inmutable, con `Context.Key<T>` tipada, un contexto raíz, `with(key, value)` y `get(key)` que devuelve `Optional<T>`. El nombre no choca con `java.lang`.

**Queda abierto para el plan.** La cancelación y el plazo. El dominio no los necesita y el modismo de Java es la interrupción del hilo y los tiempos de espera. El plan debe decir si `Context` nace sólo con valores y se amplía en la tarea de aplicación, o si reserva ya la operación; lo primero es lo más sencillo, pero conviene que el tipo se diseñe de forma que ampliarlo no rompa a quien ya lo use.

### 2.2 Punto 2 — Errores → excepciones

**Hechos**
- Hay ocho categorías (centinelas) y cuatro tipos con datos (§1.3, `errors.go`). El objetivo nombra los cuatro tipos; los otros cuatro centinelas (`ErrUnauthorized`, `ErrForbidden`, `ErrInvalidIdentity`, `ErrUnsupported`) están en el mismo fichero de la raíz, así que entran en el porte, y `ErrInvalidIdentity` se usa en `entity.go`, `aggregate.go` e `identifier.go`.
- `errors.Is` recorre envolturas y uniones; `catch` e `instanceof` de Java no recorren `getCause()` (JLS §14.20).
- Una clase genérica no puede extender `Throwable` (JLS §8.1.2).
- Una clase de excepción sí puede ser `sealed` (JLS §8.1.1.2), y un `switch` sobre un tipo sellado es exhaustivo (JLS §14.11.1.1; JEP 441).
- Las interfaces funcionales del JDK (`Function`, `Predicate`, `Supplier`) no declaran excepciones comprobadas; `spec` y `Validation` se apoyan en funciones.
- Los nombres de Go acaban en `Error`; en Java `java.lang.Error` significa fallo grave del que no se espera recuperación (JLS §11.1.1).

**Fuentes**
- *Effective Java* 3.ª ed.: ítem 70 (comprobadas para lo recuperable, de ejecución para errores de programación), ítem 71 (evitar las comprobadas innecesarias), ítem 73 (excepciones propias de la abstracción), ítem 75 (los datos del fallo, en la excepción y en su mensaje).
- Spring Framework, `DataAccessException`: jerarquía no comprobada para que las capas intermedias no tengan que declararla. Es el precedente más conocido para repositorios.
- Fowler, «Notification» (martinfowler.com): es el patrón que `errors.go:71` nombra para `Validation`; se conserva el acumulador y sólo cambia que el resultado final se lanza.

**Opinión**
- Jerarquía no comprobada y sellada: una base abstracta `DomainException extends RuntimeException` y ocho subclases finales, una por centinela. Cuatro llevan los mismos datos que en Go: `kind` e `id`; `kind`, `id`, `expectedVersion` y `reason`; la lista inmutable de `FieldError`; `code` y `message`.
- Nombres con sufijo `Exception` (`NotFoundException`, `ConflictException`, `ValidationException`, `RuleViolationException`, …). El concepto se conserva y el sufijo es forma; fila de divergencia. Para `ErrUnsupported` conviene un nombre que no se confunda con `java.lang.UnsupportedOperationException`.
- `getMessage()` reproduce los cuatro formatos de `Error()`; la diferencia de `%q` (§1.7) va en una fila.
- Las fábricas `NotFound`, `Conflict` y `Violation` pasan a constructores o fábricas estáticas.
- Para la coincidencia a través de envolturas, o bien un ayudante que busque en `getCause()` y `getSuppressed()`, o bien la convención «las excepciones de dominio no se envuelven» y una línea para el caso de `errors.Join`. El plan elige; lo segundo es más sencillo.
- Con excepciones, las variantes `Must*` dejan de distinguirse del constructor: una sola fábrica por tipo y fila de divergencia.
- `Validation` necesita una forma de absorber una excepción (`merge(prefix, excepción)`) y una de terminar (lanzar si hay errores). `Validator.validate` pasa a lanzar, y `ValidateAll` atrapa sólo `ValidationException`.
- Rendimiento (pesa en el cuestionario): crear una excepción cuesta sobre todo por la traza. Suprimirla con el constructor protegido de cuatro argumentos de `Throwable` es posible, pero opino que no debe hacerse sin medir: una validación sin traza es difícil de depurar.

### 2.3 Punto 3 — El tipo genérico en ejecución → `Class<E>`

**Hechos**
- En los cuatro paquetes Go usa el tipo en ejecución en cuatro sitios, y ninguno necesita `Class<E>` en una firma de Java:
  - `entity.go:35` (`%T` en un mensaje): con el id ya en la mano, `id.getClass()`. El texto del mensaje cambia (Go escribe `paquete.Tipo`) y lleva fila.
  - `entity.go:49` (`reflect.TypeOf(a) == reflect.TypeOf(b)`): `a.getClass() == b.getClass()`.
  - `spec/expr.go:161` (`%T` en la rama por defecto): inalcanzable con una interfaz sellada.
  - `traits/helpers.go:16-26` (buscar un método `Equal` por reflexión): `Objects.equals`, siempre que los tipos definan `equals` como su `Equal`. Un `BigDecimal` suelto en una instantánea necesita `compareTo`, porque su `equals` distingue la escala; el comentario de `helpers.go:10-11` cita «decimales».
- Las funciones genéricas del alcance (`NewBaseAggregateRoot[ID]`, `All[T]`, `None[T]`, `Text[T]`, `MarkPersisted[ID]`, `SameIdentity[ID]`) sólo usan el parámetro de tipo en compilación: la inferencia de Java basta.
- Donde hará falta es fuera del alcance: `reflect.TypeFor[E]()` en `pkg/events/event.go:30`, `pkg/application/messaging/messaging.go:34`, `pkg/persistence/memory/memory_repo.go:55` y `pkg/persistence/sqlrepo/repository.go:32`.
- Java borra los parámetros de tipo en ejecución (JLS §4.6); la forma estándar de recuperarlos es pasar el literal de clase (JLS §15.8.2).

**Fuente.** *Effective Java* ítem 33 (el testigo de tipo `Class<T>` como clave); precedentes en el JDK: `EnumSet.noneOf(Class<E>)`, `ServiceLoader.load(Class<S>)`.

**Opinión.** La convención se escribe ahora y se aplica después: «donde Go lee el tipo de `T` en ejecución (`reflect.TypeFor[T]`, `var zero T` con `%T`, o un `switch` sobre el tipo), la operación de Java recibe `Class<T>` como parámetro explícito, justo después del contexto; donde Go sólo usa `T` en compilación, no se añade». En el dominio, cero apariciones.

### 2.4 Lo ya contestado por el asesor, que se adopta

- **Coordenadas.** `io.github.jhermoso:karpo-fw-java`, versión propia; paquete raíz `io.github.jhermoso.karpo.fw` con `domain`, `domain.spec`, `domain.vocab` y `domain.traits`; un solo módulo, sin `module-info.java`, con `Automatic-Module-Name` en el manifiesto. A confirmar por Javier antes de publicar o de que Theros genere código.
- **Ausencia.** No hay instancias «cero»; `Optional` en los retornos; nunca `null`.
  - Conservan `isZero()`: `Identifier`, `UUID`, `LongID` y `Premises`. `Money` conserva `Zero(currency)` e `isZeroAmount()` y pierde `isZero()`.
  - Pasan a ausencia: `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode`, `Date`, `Email`, `IBAN`, `Identification`, `Name`, `Phone`, `Tag`, `Description`, `Remark`, `URL`, `ValidPeriod`, `FactReference` y `Actor{}`.
  - Un argumento requerido que llega `null` lanza la misma validación donde Go valida el cero: `currency/required` (`money.go:23`), `name/required` y `justification/required` (`regulation.go:77-80`), `partyId/required` (`actor.go:24`), `from/required` (`period.go:31`), `factId/required` (`fact.go:21`), `country/required` (`identification.go:54`). Donde Go no valida, `Objects.requireNonNull` con fila.
  - El formato en el cable (`""` u omitido ↔ ausente) queda como obligación de la tarea que traiga Jackson.
- **Nombres frente al JDK.** Tipos propios `domain.UUID`, `vocab.Date` (envuelve `LocalDate`) y `vocab.URL`; `Decimal` → `java.math.BigDecimal` con las funciones sueltas en `vocab.Decimals`; `Clock` → `java.time.InstantSource` con un contenedor `DomainClock` cuyo `set` devuelve un `AutoCloseable`; `time.Time`, `Duration`, `Location`, `Weekday` → `Instant`, `Duration`, `ZoneId`, `DayOfWeek`.

Paso del criterio de ausencia tipo a tipo, que el asesor dejó al analista:

| Tipo | ¿La API de Go construye o usa su cero? | Resultado |
|---|---|---|
| `Spec[T]{}` | Sí, documentado («el valor cero lo selecciona todo», `spec.go:29`) | No hay cero en Java: equivale a `Spec.all()`; fila, y el caso «zero spec» lleva línea |
| `Activation{}`, `TestFlag{}` | Sí, es el estado inicial (activo; dato real) | Constructor sin argumentos con ese estado |
| `Validity{}` | Sólo al incrustar sin inicializar; `NewValidity` exige un periodo | No existe en Java: se exige el periodo |
| `Audited{}` | Sí, es «todavía sin sellar» (`audit.go:39,52`) | Estado inicial válido; el sello es `Optional` hasta el primer `stamp` |
| `AuditStamp` | `ModifiedAt` y `ModifiedBy` son `omitzero` | Partes opcionales |
| `EventMeta` | Sí: `NewEventMeta()` deja vacíos los tres campos del agregado, y son `omitempty` | Partes opcionales visibles en el tipo, o dos fábricas; lo decide el plan |
| `TagSet{}` | Sí: el conjunto vacío es válido (`tag.go:53`, prueba l. 288) | Se conserva |
| `Percentage{}`, `Decimal{}` | Son el 0 numérico | Sin tipo «ausente»: el 0 se construye; `null` no se admite |
| `PageRequest{}`, `Page{}` | Se normalizan en uso | Sin cero: valores por defecto en la construcción |
| `Order[T]{Field, Desc}` sin comparador | Sí (`order.go:16-18`) | El comparador es una parte opcional |
| `Compare.Value` nil | Sí, en `IsNull`/`IsNotNull` (`expr.go:57-58`) | Parte opcional del nodo: `Optional<Object>` o admitir `null` como excepción anotada |
| `FieldChange.Old`/`New` nil | Sí, en altas y bajas (`audit.go:85,90`) | Partes opcionales |
| `RegulationSource.Description`/`Justification` | Sí (`omitzero`) | Partes opcionales; como el constructor de Go no fija `Description`, Java necesita una vía para darla |

Repaso de nombres frente a `java.lang`, también pendiente: ningún tipo público de los cuatro paquetes se llama como uno de `java.lang` (cotejados `Record`, `Enum`, `Number`, `Error`, `Exception`, `Module`, `Package`, `Process`, `Runtime`, `Thread`, `Iterable`, `Comparable`, `Override`, `Void`, `IO`, `ScopedValue`). Lo que hay son:
- **Palabras reservadas:** `spec.New` (`new`) y `UnitOfWork.Do` (`do`) necesitan otro nombre, con fila. `Const` no choca.
- **Funciones constructoras que en Java se llamarían como un tipo:** `spec.Comparable`, `spec.Optional`, `spec.Collection`, `spec.Time`, `spec.Text`, `spec.Ordered`. Pasan a fábricas estáticas en minúscula, sin choque real.
- **Choques con tipos que no se importan solos:** `vocab.Date` con `java.util.Date` y `java.sql.Date`, `vocab.URL` con `java.net.URL`, `traits.Temporal` con `java.time.temporal.Temporal`, `domain.UUID` con `java.util.UUID`. Estorbarán en persistencia, no aquí.

### 2.5 Otras convenciones que el inventario obliga a fijar

| Asunto | Hecho | Referencia | Opinión |
|---|---|---|---|
| Incrustación de `BaseEntity` y `BaseAggregateRoot` | Go incrustó porque no tiene despacho dinámico (`entity.go:8-13`); el original en C# eran clases abstractas | JLS §8.1.1.1; Evans, *Domain-Driven Design*, cap. 5 y 6; Vernon, *Implementing DDD*, cap. 10 | Clases base abstractas en Java |
| Interfaces selladas (`AggregateRoot`, `Auditable`, `Expr`) | Go sella con métodos no exportados | JEP 409, JLS §9.1.1.4 | `sealed interface AggregateRoot<ID> permits BaseAggregateRoot` con la clase base `non-sealed`; `markPersisted` como método estático público que llama a un `setVersion` de acceso de paquete. `Expr` sellada con siete `record` |
| Rasgos incrustados (`Activation`, `Validity`, `Audited`, `TestFlag`) | Un agregado de Go incrusta varios y recibe sus métodos; Java no tiene herencia múltiple de estado | *Effective Java* ítem 18 (composición antes que herencia) e ítem 20 (interfaces con métodos por defecto) | El rasgo es un objeto componente y la interfaz delega en él con métodos por defecto. Cambia la forma de las interfaces (`Activatable` pasa a exponer el componente): fila, y la decisión es del plan. `stamp` queda con acceso de paquete |
| Identificadores tipados | En Go heredan `String()`; en Java un método por defecto de una interfaz **no puede** redefinir `toString` (JLS §9.4.1.2), así que un `record PartyId(UUID value)` imprimiría `PartyId[value=…]` | JLS §9.4.1.2, §8.10 | El plan elige entre dos formas: clases base abstractas (`UuidIdentifier`, `LongIdentifier`) con `equals`, `hashCode` y `toString` hechos, o `record` más un método de texto con nombre propio en `Identifier`. Es la convención que más usará el generador de Theros |
| Constructor canónico de un `record` | Debe ser al menos tan accesible como el `record` (JLS §8.10.4), así que no hay «constructor privado y fábrica que valida». `Actor` necesita a la vez validar (`NewActor`) y permitir `SystemActor`, que tiene el id nulo | JLS §8.10.4; *Effective Java* ítem 1 (fábricas estáticas) e ítem 17 (inmutabilidad) | `record` donde el canónico pueda validar todo; clase final con fábricas donde no (al menos `Actor`). Los structs de Go con campos públicos (`Premises`, `Identification`, `FactReference`, `RegulationSource`, `AuditStamp`, `FieldError`) se pueden construir sin validar: el plan dice para cada uno si Java lo impide (más estricto, fila) o lo conserva. `Premises` se valida a propósito sólo en `Normalized` |
| `Equal` → `equals` | `Money`, `Percentage`, `ValidPeriod`, `TagSet` definen `Equal`; `Equaler[T]` no tiene usuarios | *Effective Java* ítems 10 y 11 | `equals`/`hashCode` con la semántica de `Equal`; `Equaler` desaparece con fila |
| `String()` → `toString()` | Es contrato en ids, códigos, `Money`, `Phone`, etc. | — | `toString()` devuelve el texto canónico; un ausente ya no imprime `""` |
| Adaptadores de función | `FactoryFunc`, `UnitOfWorkFunc`, `ValidatorFunc` | JLS §9.8 (interfaces funcionales) | Sobran: las interfaces son funcionales y admiten lambda. Fila; `TestFactoryFunc` se porta con una lambda |
| Retornos dobles | `(valor, bool)` en `To()`, `Duration()`, `ValidCheckDigit`; `(bool, error)` en `ExpireAt`; `(int, error)` en `Cmp` | Javadoc de `Optional`; *Effective Java* ítem 55 | `Optional` para «coma-ok»; valor más excepción para «valor, error». `ValidCheckDigit(valid, known)` necesita forma propia (`Optional<Boolean>` o un enumerado de tres valores) |
| `nil` como «todo» en `spec` | `From(nil)`, `And` y `Or` saltan nil, `Any(nil)`, `None(nil)`, repositorio con especificación nil | — | Con la regla de no usar `null`: `Spec.all()` y sobrecargas sin argumento; fila y línea para el caso «any nil» |
| `DocumentKind` | Tipo cadena abierto: cualquier valor llega a la regla genérica y es el código del error | — | Un `enum` cerraría el conjunto y sería una divergencia de contrato; alternativa, `record` con constantes. Lo decide el plan, con fila |
| `Op` | Numerado desde 1 con texto | — | `enum` con su texto; los números no se serializan en este alcance |
| `Format` | `%#v` es sintaxis de Go; su fin son «logs y mensajes de error» (`expr.go:122`) | — | Formato propio en Java que conserve el caso probado; fila |
| Entero de `Offset` | 64 bits en Go | — | El plan elige `long`, o `int` saturando en `Integer.MAX_VALUE`; fila |
| Escala del `BigDecimal` | En Go no se observa (texto sin ceros, `Equal` numérico); en Java `scale()` y `toString()` sí | Javadoc de `BigDecimal` | Fila: «la escala de un resultado no es contrato; el texto canónico se obtiene con `Decimals`» |
| Varargs genéricos | `And(others ...Specification[T])` | JLS §9.6.4.7 (`@SafeVarargs`) | Métodos finales o estáticos con `@SafeVarargs` |
| Texto | §1.7: espacios, mayúsculas, longitudes y orden | Especificación de Go (`strings`, `unicode`); Javadoc de `Character` y `String` | Un único ayudante interno en `vocab` (espacio de Go, colapso de espacios, mayúsculas y minúsculas simples por punto de código, longitud en puntos de código y en bytes UTF-8, orden por punto de código) con sus pruebas |
| Correo y URL | El JDK no trae equivalentes fieles (§1.7) | RFC 5322 §3.2.3 y §3.4.1; RFC 3986; código de `net/mail` y `net/url` | Validadores propios, y una tabla diferencial: generar con Go, desde una carpeta desechable, pares entrada → aceptada y forma normalizada, y portarlos como datos de una prueba parametrizada. Lo que no se garantice, a divergencias |
| UUID v7 | `identifier.go:59-90` | RFC 9562 §5.7 y §6.2 (método 1, contador de 12 bits); Javadoc de `SecureRandom` | Sección crítica única, como en Go; `record UUID(long msb, long lsb)` con orden sin signo si se añade `Comparable` |
| Dinero | — | Fowler, *Patterns of Enterprise Application Architecture*, «Money» (incluye el reparto sin perder céntimos, que es `Allocate`); *Effective Java* ítem 60; ISO 4217 | Encaja tal cual. JSR 354 y Joda-Money quedan descartadas: son dependencias fuera de la lista |
| Especificación, repositorio, unidad de trabajo | — | Evans y Fowler, «Specifications» (1997); Evans, cap. 6 y 9; Fowler, PoEAA, «Repository» y «Unit of Work». Precedentes de forma en Java: `Specification`, `Page` y `Pageable` de Spring Data | El árbol de expresiones como dato (`sealed` + `record`, recorrido con `switch` exhaustivo, JEP 441) es la forma directa del `Expr` de Go |
| Algoritmos de control | — | ISO 13616 e ISO 7064 (IBAN, MOD 97-10 y MOD 11,10); UIT-T E.164; ISO 3166-1/-2, ISO 639-1 | Se portan literalmente, con las tablas de Go como dato |

### 2.6 Esqueleto de construcción

**Hechos**
- JaCoCo: el objetivo `check` admite una regla por `PACKAGE` con contador `LINE` y mínimo `COVEREDRATIO` 0.80, y se liga a `verify` (documentación de JaCoCo, «check»; `FORMA-DE-TRABAJO.md` §8).
- PIT: se invoca paquete a paquete con `-DtargetClasses` y `-DtargetTests`, con `-DexcludedClasses` para los subpaquetes (`FORMA-DE-TRABAJO.md` §8). El paquete raíz `domain` tiene tres subpaquetes, así que su medida siempre lleva exclusiones.
- `-q verify` no debe imprimir nada si todo va bien (`CLAUDE.md`).
- La configuración regional de la máquina es `es_ES`.
- El reloj del dominio y el registro de reglas son estado global.

**Opinión**
- El primer paso de la construcción debería ser el esqueleto con una clase y una prueba triviales, y ejecutar `verify` y PIT antes de portar nada: es donde puede aparecer una incompatibilidad con el bytecode de JDK 25 o entre `pitest-junit5-plugin` 1.2.3 y la versión de JUnit elegida. Elegir la línea 5 o la 6 de JUnit depende de esa prueba.
- Versiones fijadas en el `pom.xml`, `maven.compiler.release` 25 y codificación UTF-8.
- Sin ejecución paralela de pruebas.
- Las pruebas no deben depender de la configuración regional.

---

## 3. Hechos, opiniones y lo no comprobado

### 3.1 Hechos (comprobados en esta sesión)
- Todo §1: lectura con fichero y línea de la copia fijada; `go test -cover` de los cuatro paquetes; `go tool cover -func`; `.\mvnw.cmd -v`; `maven-metadata.xml` de Maven Central.
- La tabla de §1.7: ejecución real en Go 1.27.0 con `shopspring/decimal v1.4.0` y en OpenJDK 25.0.5.
- En §2, lo que figura bajo «Hechos» con cita de línea.

### 3.2 Opiniones
- Todo lo que figura bajo «Opinión» en §2.1 a §2.6.
- La recomendación de la tabla diferencial para correo y URL.
- El orden «esqueleto y PIT primero».

### 3.3 Lo que no he podido comprobar
- **Que JaCoCo 0.8.16, PIT 1.30.2 y `pitest-junit5-plugin` 1.2.3 funcionen con bytecode de Java 25 y con JUnit 6.1.3 o 5.14.5.** No se ha ejecutado ninguna construcción de Maven: no hay `pom.xml`. Sólo consta que esas versiones existen.
- Los números de sección de la JLS, los números de JEP y los ítems de *Effective Java*: citados de memoria, sin el texto delante. También de memoria, que `StructuredTaskScope` siga en vista previa en Java 25 y los nombres exactos de las API de gRPC, OpenTelemetry, Reactor y Spring citadas como precedente.
- La equivalencia completa entre `net/mail.ParseAddress` y la gramática que deduzco: sólo probé 20 entradas y no leí su código (por ejemplo, qué admite dentro de un literal de dominio).
- La equivalencia de `net/url` más allá de las 16 entradas probadas (IPv6 con zona, escapes en el host, fragmentos).
- Que `unicode.IsLetter`/`IsDigit`/`IsSpace` de Go 1.27 y `Character.isLetter`/`isDigit` de JDK 25 usen la misma versión de Unicode y coincidan en todos los puntos de código.
- El comportamiento con NaN y con cero negativo en Java (documentado, no ejecutado).
- El de `time.Date` frente a `LocalDate.atStartOfDay(zone)` cuando la medianoche local no existe por un cambio de hora.
- `BigDecimal.longValue()` frente a `IntPart()`: coincide en los dos casos probados, uno con desbordamiento; no lo he demostrado en general (la documentación de `big.Int.Int64` dice que el resultado es indefinido si no cabe).
- Si JaCoCo descuenta los métodos generados de los `record` o los constructores privados de las clases de utilidades al medir líneas.
- Cómo usan estos tipos los paquetes fuera del alcance, salvo las apariciones citadas. No he leído `docs/LENGUAJE-UBICUO.md` ni `docs/RASGOS-TRANSVERSALES.md` de la referencia, que explican el porqué de algunos tipos.
- El tiempo que tardará PIT: no ejecutado.

### 3.4 Avisos para quien siga
- Las cifras de cobertura de Go son de sentencias y las de JaCoCo de líneas: sirven para saber dónde faltan pruebas, no como predicción.
- Mientras medía, una de las ejecuciones de `go test` tardó varios minutos porque la máquina tenía otros procesos de Go en marcha, ajenos a esta sesión; no afecta al resultado.

---

## 4. Consultas al asesor

Ninguna nueva. Las tres anteriores están contestadas y adoptadas (§2.4). Las decisiones abiertas de §2.1, §2.2 y §2.5 son de diseño, reversibles, y corresponden al planificador.
