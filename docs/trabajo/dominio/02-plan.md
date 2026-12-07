# Plan — tarea «dominio» (cuarta versión: la tercera, arbitrada por la sesión que lanzó el arnés)

**Arbitraje (2026-12-07, §3 de `docs/FORMA-DE-TRABAJO.md`).** La tercera versión se quedó sin aprobar con cuatro hallazgos. La sesión que lanzó el arnés los ha comprobado ejecutando Go 1.27.0 (programa desechable fuera del repositorio, con un `go.mod` que declara `go 1.27.0`) y los ha resuelto así; lo demás no se ha tocado:

- **A1. Analizador de IP.** Correo y URL dependen de `netip.ParseAddr`. Entra un tercer fichero traducido, `GoNetip.java` (§5.4.3, nueva), compartido por los dos. Corregidas la gramática de §5.4.1, la lista de funciones de §5.4.2, §3, D-F de §4, los briefs de T6a y T6, la nota de procedencia de §5.6, las estimaciones de líneas y el umbral de parada.
- **A2. Plegado y Unicode.** `equalFold` (§5.1) gana tres pares; la divergencia 7, D-E.2 y §8 dicen los hechos medidos (Go 1.27.0 = Unicode 17.0.0; JDK 25 = Unicode 16) en vez de «no comprobado».
- **A3. Menores.** Divergencia 14 (colecciones con decimales de distinta escala); mensaje de `UUID.parse` (§5.3); `EventMeta.create` en §5.7; `Name.equalFold` en lugar de `Name.equalsIgnoreCase`.
- **A4. Decisiones de Javier ya tomadas (2026-12-07, preguntadas por la sesión):** entra el código traducido de la biblioteca de Go con su aviso BSD-3-Clause (`net/mail`, `net/url` y `net/netip`), y las coordenadas son `io.github.jhermoso:karpo-fw-java` con paquete raíz `io.github.jhermoso.karpo.fw` (§10).
- **A5. Etiqueta de la referencia.** Theros fija desde hoy `karpo-fw-go` v0.5.0 (`73b0cb00dc385b0d78bfd00878421dfe608c00c0`). `pkg/domain` es idéntico en v0.3.0 y v0.5.0: `git rev-parse v0.3.0:pkg/domain` y `git rev-parse v0.5.0:pkg/domain` dan el mismo árbol, `f8e6beb7ba8d94ac4944ee37475846a300b15cae` (comprobado en la copia fijada). Todo lo que este plan cita de `c5a95977` vale tal cual para v0.5.0. La sesión que lanza cambia la etiqueta en `README.md` y `CLAUDE.md` y pone la copia fijada en v0.5.0 antes de construir; `docs/correspondencias.md` nombra la referencia como «`karpo-fw-go` v0.5.0 (`73b0cb0`); `pkg/domain` idéntico al de v0.3.0». Las citas de `approval/…`, `pkg/testing/…` y `examples/…` de la divergencia 15 son de v0.3.0 y son sólo ilustrativas.

**Este plan se basta solo.** Quien lo ejecute no tendrá el análisis: todo lo que necesita está aquí o en un fichero y línea de la copia fijada de Go, `.work/karpo-fw-go` (`git rev-parse HEAD` = `c5a95977eb10f820c9140a3533b0e0bea56355e7`, comprobado al escribirlo). Las rutas de Go sin prefijo son relativas a `.work/karpo-fw-go/pkg/domain/`; las que empiezan por `pkg/` lo son a `.work/karpo-fw-go/`. La copia fijada sólo se lee.

**No se ha ejecutado ninguna construcción de Maven:** lo que el plan dice de JaCoCo, PIT y JUnit con JDK 25 lo confirma la tarea T0.

**Qué cambia respecto a la versión anterior** (cuatro bloques; lo demás no se ha tocado):

1. **Licencia de `Email` y `URL`.** Se elige traducir el código de `net/mail` y `net/url` de Go (y, tras el arbitraje, `net/netip`) con atribución BSD-3-Clause (§3, §5.4.1, §5.4.2, brief de T6, punto 5 de T8, fichero nuevo `THIRD-PARTY-NOTICES.md`, decisión 2 de §10).
2. **`GoText.equalFold`.** Regla nueva (§5.1) que reproduce las órbitas de plegado de más de dos miembros, con siete filas nuevas en la tabla de `GoTextTest`. Los resultados de Go de esas filas se han ejecutado al escribir esta versión (Go 1.27.0, programa desechable fuera del repositorio).
3. **`&domain.ValidationError{}` y constructores más estrictos.** §2.2 dice cómo se porta ese sub-caso; las divergencias 1 y 17 recogen el invariante de `Compare`, el rechazo de `null` en los `record` y el rechazo de la lista vacía.
4. **Menores.** C6 dice cuándo va constructor y cuándo fábrica; la divergencia 10 lista todos los añadidos y §5.7 da la procedencia de las clases contenedoras; la referencia del mensaje de `NotFoundException` es `errors.go:43`.

Las cifras no cambian: 17 divergencias, 40 pruebas, 9 sub-casos sin equivalente.

---

## 1. Paquetes afectados

Paquete raíz Java: `io.github.jhermoso.karpo.fw`. Un solo módulo Maven, sin `module-info.java`.

| Paquete Java (nuevo) | Se porta de | Cómo cambia |
|---|---|---|
| `…fw.internal` | (no existe en Go) | Nuevo. Una clase `GoText` que reproduce la semántica de texto de Go que el JDK no da igual. Pública por necesidad (no hay módulos), documentada como «no es API». Sólo JDK |
| `…fw.domain.spec` | `spec/` (`expr.go`, `spec.go`, `field.go`, `order.go`) | `Expr` pasa a interfaz sellada con 7 `record`; `Op` a `enum`; `Spec` a clase final; los 8 campos tipados a clases con fábricas en `Fields`; `Order` a clase final. Depende sólo de `internal` |
| `…fw.domain` | raíz (`aggregate.go`, `clock.go`, `entity.go`, `envelope.go`, `errors.go`, `event.go`, `factory.go`, `identifier.go`, `page.go`, `repository.go`, `validator.go`, `value_object.go`) | Clases base abstractas en vez de incrustación; jerarquía sellada de excepciones; `Context` nuevo; `DomainClock`; identificadores con clases base. Depende de `spec` e `internal` |
| `…fw.domain.vocab` | `vocab/` (todos los `.go` que no son de prueba) | Tipos de valor como `record` o clase final; `BigDecimal` + `Decimals`; analizadores de correo y URL traducidos de la biblioteca estándar de Go. Depende de `domain` e `internal` |
| `…fw.domain.traits` | `traits/` (`traits.go`, `activation.go`, `validity.go`, `audit.go`, `helpers.go`) | Rasgos como objetos componente; interfaces de lectura como en Go. Depende de `domain` y `vocab` |
| — | `approval/` | No se porta. Línea «pendiente» en `docs/correspondencias.md` §5 y en `BACKLOG.md` |

Orden sin ciclos: `internal → spec → domain → vocab → traits`.

Ficheros fuera de `src/`: `pom.xml` (nuevo), `docs/correspondencias.md` (nuevo), `BACKLOG.md` (nuevo), `THIRD-PARTY-NOTICES.md` (nuevo, lo crea T6), `README.md` (estado y una línea en «Licencia»). `CLAUDE.md` no cambia: la orden de «Comprobar» sigue siendo `.\mvnw.cmd -q verify`.

---

## 2. Artefactos y patrones de obligado cumplimiento

### 2.1 Convenciones del framework (van a `docs/correspondencias.md` §1)

| N.º | Convención | Regla |
|---|---|---|
| C1 | **Contexto** | `context.Context` → `domain.Context`, objeto inmutable explícito, **primer parámetro** de toda operación que en Go lo recibe. Nunca estado ambiental (`ThreadLocal`, `ScopedValue`). Nace sólo con valores; la cancelación y el plazo se añadirán como métodos nuevos en la tarea de aplicación (la clase es final y nadie la implementa: ampliarla no rompe a nadie) |
| C2 | **Errores** | Ver §2.1.1 |
| C3 | **Genéricos** | Ver §2.1.2 |
| C4 | **Ausencia** | No hay instancias «cero». Retornos opcionales con `Optional`; ningún parámetro ni retorno es `null`. Un `null` donde Go valida el cero lanza esa misma `ValidationException` (`currency/required` `money.go:23`; `name/required` y `justification/required` `regulation.go:77-80`; `partyId/required` `actor.go:24`; `from/required` `period.go:31`; `factId/required` `fact.go:21`; `country/required` `identification.go:54`); en el resto, `Objects.requireNonNull` (NPE). Conservan `isZero()`: `Identifier`, `UUID`, `LongID`, `Premises` |
| C5 | **Nombres** | Los nombres de **tipo** se conservan literales (`UUID`, `LongID`, `IBAN`, `URL`, `ValidPeriod`…), salvo: sufijo `Error` → `Exception`; choque con palabra reservada. Los **métodos** van en lowerCamel con los acrónimos como palabra (`baseUuid()`, `isZero()`). Operaciones aritméticas y de comparación con el nombre del JDK (`subtract`, `multiply`, `negate`, `compareTo`, `size`) |
| C6 | **Fábricas y constructores** | `NewX`/`MustX` de un **valor** (inmutable, validado) → una sola fábrica estática `X.of(...)` que lanza; `ParseX` → `X.parse`. Los `record` validan y normalizan además en su constructor canónico. Van con **constructor público**: (a) las excepciones, por idioma de Java y para poder subclasificarlas; (b) los componentes mutables con estado (`Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`), cuyo `new` sin validación equivale al valor cero útil de Go; su reconstrucción desde persistencia es `X.restored(...)`. Las clases base abstractas, con constructor protegido |
| C7 | **`record` o clase** | `record` cuando el constructor canónico puede validar y normalizar los componentes tal como llegan. Clase final con constructor privado y `equals`/`hashCode`/`toString` propios cuando no (lista en §5) |
| C8 | **Texto** | `String()` → `toString()`, que devuelve el texto canónico. `MarshalText`/`UnmarshalText` → `toString()` y la fábrica. La forma en el cable (JSON, `""` ↔ ausente, nombres de campo, `omitempty`) es obligación de la tarea que traiga Jackson (`BACKLOG.md`) |
| C9 | **Igualdad** | `Equal` → `equals`/`hashCode` con la misma semántica. `Equaler[T]` (`value_object.go:25-27`, sin usuarios) desaparece |
| C10 | **Retornos dobles** | `(valor, ok)` → `Optional`; `(valor, error)` → valor o excepción |
| C11 | **Adaptadores de función** | `FactoryFunc`, `UnitOfWorkFunc`, `ValidatorFunc` desaparecen: las interfaces son `@FunctionalInterface` |
| C12 | **Sellado** | Método no exportado de Go → `sealed` o miembro con acceso de paquete |
| C13 | **Decimales** | `BigDecimal`. La escala de un resultado no es contrato; el texto canónico se obtiene con `Decimals`. Nunca `BigDecimal.toString()`, `equals` ni `divide` sin escala |
| C14 | **Tiempo** | `time.Time` → `Instant` (sin zona: `.UTC()` no aplica); `Duration`, `ZoneId`, `DayOfWeek`, `Month`; `Clock` → `java.time.InstantSource` |
| C15 | **Varargs y listas** | Varargs genéricos sólo en métodos `static` o `final` con `@SafeVarargs`; en métodos de interfaz, `List<…>` |

#### 2.1.1 C2 — Errores (convención completa)

Go tiene ocho centinelas (`errors.go:12-30`) y los usa de **cuatro formas**. Las cuatro tienen forma Java:

| Forma en Go | Ejemplo en v0.3.0 | Forma en Java |
|---|---|---|
| (1) Tipo con datos que coincide con un centinela | `NotFound(kind, id)`, `Conflict(…)`, `&ValidationError{…}`, `Violation(code, msg)` (`errors.go:33-97`) | Constructor **con datos** de la clase de la categoría: `new NotFoundException(kind, id)` |
| (2) Centinela con texto libre: `fmt.Errorf("%w: …", ErrX)` | `pkg/application/authz/context.go:65-81`, `pkg/application/messaging/messaging.go:119,227`, `pkg/persistence/sqlrepo/migrate.go:60-124,489`, `pkg/persistence/memory/idempotency.go:52`, `approval/approval.go:51-55` | Constructor **con detalle** de la misma clase: `new ValidationException("envelope without id")`. Mensaje = texto del centinela + `": "` + detalle, idéntico al de Go |
| (3) Centinela desnudo | `return nil, domain.ErrValidation` (`pkg/distribution/authorize.go:135`) | Constructor **sin argumentos**: `new ValidationException()`. Mensaje = texto del centinela |
| (4) Subcentinela que envuelve un centinela y se comprueba por los dos | `approval.ErrPending` → `ErrConflict` (`approval/approval.go:130`); `authz.ErrNoCredentials`, `ErrInvalidCredentials` → `ErrUnauthorized` (`pkg/application/authz/authz.go:59-61`); `sqlrepo.ErrMigrationLocked` → `ErrConflict` (`pkg/persistence/sqlrepo/migrate.go:498`) | **Subclase** de la clase de la categoría, declarada en el paquete del subcentinela: `final class PendingException extends ConflictException`, que llama a `super("approval.pending: there is already…")`. `errors.Is(err, ErrPending)` → `catch (PendingException e)`; `errors.Is(err, ErrConflict)` → `catch (ConflictException e)` |

Reglas:

- **Jerarquía no comprobada.** `abstract sealed class DomainException extends RuntimeException` permite exactamente **ocho clases de categoría**, una por centinela, **`non-sealed` y no finales**. El conjunto de categorías es cerrado (un `switch` de patrones sobre `DomainException` con las ocho es exhaustivo, y una novena rompe la compilación); dentro de una categoría cualquiera puede añadir subclases.
- **Los datos de las formas (1) son opcionales en el tipo**, porque las formas (2), (3) y (4) no los tienen: `kind()`, `id()`, `reason()`, `code()` devuelven `Optional`; `expectedVersion()`, `OptionalLong`; `errors()`, una lista que puede estar vacía. Es el equivalente de `errors.As(err, &nf)`: en Go también puede fallar para un error que sí coincide con el centinela.
- `errors.Is(err, ErrX)` → `catch (XException e)` o `instanceof`.
- **Las excepciones de dominio no se envuelven** en otra excepción: quien necesita añadir contexto lanza otra de la misma categoría con detalle. Una causa técnica se conserva con `initCause`. `errors.Is` a través de `errors.Join` no tiene equivalente (divergencia 2).
- Conservan la traza (no se suprime sin medir; §4 D-B).
- Las capas que usen `CompletableFuture` o ejecutores desenvuelven `CompletionException`/`ExecutionException` en su frontera.

Prueba de la convención (`DomainExceptionTest`, T2): las cuatro formas para las ocho categorías (mensaje exacto); una subclase de prueba `PendingException extends ConflictException` atrapada como ella misma, como `ConflictException` y como `DomainException`; un `switch` de patrones sin `default` sobre `DomainException` que compila y clasifica las ocho; los accesores vacíos en las formas sin datos.

#### 2.1.2 C3 — Genéricos (convención completa)

- La operación Java recibe **`Class<T>` como parámetro explícito, justo después del contexto**, cuando Go obtiene el tipo de `T` en ejecución **para decidir comportamiento o sin tener un valor de ese tipo**: `reflect.TypeFor[T]()`, registros por tipo, `switch` de tipo sobre `T`. Casos conocidos, todos fuera de esta tarea: `pkg/events/event.go:30`, `pkg/application/messaging/messaging.go:34`, `pkg/persistence/memory/memory_repo.go:55`, `pkg/persistence/sqlrepo/repository.go:32`.
- Cuando Go lee el tipo de **un valor que la operación ya tiene** (`%T` de un argumento, `reflect.TypeOf(a)`), Java usa `valor.getClass()` y no se añade parámetro.
- Cuando Go sólo usa `T` en compilación, no se añade nada.
- **Aplicación en el dominio: ninguna firma de §5 recibe `Class<T>`.** Los cuatro usos de tipo en ejecución:
  - `entity.go:34-35` (`var zero ID` y `%T` en el mensaje de `NewBaseEntity`): el `id` recibido es del mismo tipo que `zero`, así que se usa `id.getClass().getName()`. **Excepción declarada a la regla y divergencia 11:** no se pide `Class<ID>` a `BaseEntity`/`BaseAggregateRoot`, porque obligaría a cada entidad y a cada agregado (y al generador de Theros) a pasar la clase sólo para ilustrar un mensaje de error: complejidad innecesaria. Consecuencia: con `id == null` no hay valor del que leer la clase y el mensaje dice `identifier must not be zero`.
  - `entity.go:49` (`reflect.TypeOf(a) == reflect.TypeOf(b)`): `a.getClass() == b.getClass()`.
  - `spec/expr.go:161` (`%T` en la rama por defecto de `Format`): inalcanzable con una interfaz sellada; desaparece.
  - `traits/helpers.go:16-26` (método `Equal` por reflexión): ver §5.5 y divergencia 14.

### 2.2 Tabla de pruebas Go → JUnit

Regla de nombres: clase `<Tipo>Test` en el mismo paquete; el método se llama como la prueba de Go sin `Test` y en lowerCamel. Las tablas de Go pasan a `@ParameterizedTest`. Cada fila se copia a `docs/correspondencias.md` §4 con el nombre final. Cada prueba se porta leyendo su fuente (fichero y línea indicados).

**`domain_test.go`**

| Prueba de Go (línea) | JUnit | Lo que no se porta y por qué |
|---|---|---|
| `TestUUID_FormatParseAndVersion` (66) | `UUIDTest#formatParseAndVersion` | — |
| `TestUUID_IsMonotonic` (82) | `UUIDTest#isMonotonic` | — |
| `TestTypedIdentifiers` (93) | `IdentifierTest#typedIdentifiers` | Ida y vuelta JSON: pendiente de la capa de serialización; se porta por texto (`toString`/`parse`) |
| `TestEntity_RejectsZeroIdentityAndComparesByTypeAndID` (110) | `EntityTest#rejectsZeroIdentityAndComparesByTypeAndId` | «nil tipado»: no existe en Java; el caso `null` sí |
| `TestAggregate_EventsVersionAndMetadata` (127) | `AggregateTest#eventsVersionAndMetadata` | — |
| `TestAggregateRoot_TypeSafety` (166) | `AggregateTest#typeSafety` | Es garantía de compilación: la prueba asigna el agregado a `AggregateRoot<OrderId>` y comprueba `instanceof` |
| `TestValidation_AccumulatesAndMerges` (173) | `ValidationTest#accumulatesAndMerges` | — |
| `TestErrors_MatchSentinels` (192) | `DomainExceptionTest#matchSentinels` | Caso `errors.Join` (l. 199): no aplica (C2). El caso `&domain.ValidationError{}` (l. 198) **sí se porta**, con `new ValidationException()` (forma 3): coincide con la categoría y `errors()` está vacía. Tiene equivalente, así que no cuenta entre los sub-casos sin equivalente |
| `TestPage` (208) | `PageTest#page` | `Normalize()` se prueba como comportamiento del constructor |
| `TestFactoryFunc` (232) | `FactoryTest#factoryFunc` | Con lambda (C11) |
| `TestValidators` (244) | `ValidatorTest#validators` | — |

**`spec/spec_test.go`**

| Prueba de Go (línea) | JUnit | Lo que no se porta |
|---|---|---|
| `TestFields_EvaluateInMemory` (35; 29 casos) | `FieldsTest#evaluateInMemory` (parametrizada, 29 casos) | «zero spec» se porta con `Spec.all()` (no hay valor cero); «any nil» con `any()` sin argumento; **«time eq other zone» se porta**: el valor comparado se construye desde otra zona, `OffsetDateTime.of(2026, 5, 1, 13, 0, 0, 0, ZoneOffset.ofHours(1)).toInstant()`, y debe igualar a `2026-05-01T12:00:00Z` |
| `TestComposition_BuildsFlatTranslatableTrees` (88) | `SpecTest#compositionBuildsFlatTranslatableTrees` | — |
| `TestOrder_TypedComparison` (123) | `OrderTest#typedComparison` | — |
| `TestOptionalTime` (134) | `FieldsTest#optionalTime` | — |

**`traits/traits_test.go`**

| Prueba de Go (línea) | JUnit | Lo que no se porta |
|---|---|---|
| `TestActivation` (39) | `ActivationTest#activation` | — |
| `TestValidity` (55) | `ValidityTest#validity` | — |
| `TestAuditStamp` (80) | `AuditedTest#auditStamp` | `Location() == time.UTC`: no aplica a `Instant` |
| `TestDiff` (100) | `FieldChangeTest#diff` | Mapas nil → `Map.of()` |
| `TestTestFlag` (118) | `TestFlagTest#testFlag` | — |

**`vocab/vocab_test.go` y `vocab/premises_test.go`**

| Prueba de Go (línea) | JUnit | Lo que no se porta |
|---|---|---|
| `TestName` (21) | `NameTest#name` | — |
| `TestEmail` (48) | `EmailTest#email` | — |
| `TestPhone` (63) | `PhoneTest#phone` | — |
| `TestURL` (86) | `URLTest#url` | `Parsed().Host` → `host()` |
| `TestCountryAndCurrency` (97) | `CountryAndCurrencyTest#countryAndCurrency` | — |
| `TestMoney` (110) | `MoneyTest#money` | JSON: pendiente de serialización |
| `TestChainedDiscount` (155) | `PercentageTest#chainedDiscount` | — |
| `TestStringMinPlaces` (167) | `DecimalsTest#stringMinPlaces` | — |
| `TestPercentage` (175) | `PercentageTest#percentage` | — |
| `TestDate` (193) | `DateTest#date` | JSON: pendiente |
| `TestValidPeriod` (220) | `ValidPeriodTest#validPeriod` | JSON ×2: pendiente |
| `TestTags` (279) | `TagTest#tags` | — |
| `TestIdentification` (296) | `IdentificationTest#identification` | — |
| `TestActorAndFactReference` (345) | `ActorAndFactReferenceTest#actorAndFactReference` | — |
| `TestDescriptionAndRemark` (366) | `TextTest#descriptionAndRemark` | `var r vocab.Remark` cero: no aplica (ausencia = `Optional.empty()`) |
| `TestRegionAndRegulation` (382) | `RegulationTest#regionAndRegulation` | `vocab.Description{}` → `Optional.empty()` |
| `TestCheckDigits` (402) | `CheckDigitsTest#checkDigits` | — |
| `TestIBAN` (448) | `IBANTest#iban` | — |
| `TestParseDecimal_WithoutExponent` (470) | `DecimalsTest#parseWithoutExponent` | — |
| `TestPremises` (`premises_test.go:11`) | `PremisesTest#premises` | — |

Total: 40 de 40 con equivalente; 9 sub-casos con línea de motivo (JSON ×5, nil tipado, `errors.Join`, `Location`, `Remark` cero).

### 2.3 `pom.xml`

- Coordenadas `io.github.jhermoso:karpo-fw-java:0.1.0-SNAPSHOT`, `jar`. Propiedades: `maven.compiler.release=25`, `project.build.sourceEncoding=UTF-8`, `project.reporting.outputEncoding=UTF-8`, una propiedad por versión.
- **Dependencias:** sólo `org.junit.jupiter:junit-jupiter:5.14.5` con `scope` `test` (§3).
- **Plugins, todos con versión fijada:**
  - `maven-enforcer-plugin` 3.7.0: `requireJavaVersion [25,)` y `requireMavenVersion [3.9,)`, en `validate`.
  - `maven-compiler-plugin` 3.16.0: `-Xlint:all` con `failOnWarning`; si hay que excluir alguna categoría (previsible: `serial`, por las excepciones), se excluye con un comentario que diga por qué.
  - `maven-surefire-plugin` 3.6.1: sin ejecución paralela; `argLine` = `@{argLine} -Duser.language=tr -Duser.country=TR` (las pruebas corren con región turca: un `toUpperCase()` sin control falla en vez de pasar por casualidad).
  - `maven-jar-plugin`: `Automatic-Module-Name: io.github.jhermoso.karpo.fw`.
  - `jacoco-maven-plugin` 0.8.16: `prepare-agent`; `report` y `check` en `verify`, regla `PACKAGE`, contador `LINE`, `COVEREDRATIO` mínimo `0.80`.
  - `pitest-maven` 1.30.2 con dependencia `pitest-junit5-plugin` 1.2.3: **sin ejecución ligada** a ninguna fase; `timestampedReports=false`, formatos `HTML,XML`.
  - Los demás plugins del ciclo por defecto (`clean`, `resources`, `install`, `deploy`) fijados en `pluginManagement`.
- `.\mvnw.cmd -q verify` no imprime nada si todo va bien: ninguna prueba escribe en la salida estándar.

---

## 3. Librerías de terceros

Ninguna **dependencia** entra en el framework: las de pruebas y construcción están todas en la lista de `CLAUDE.md`. **Sí entra código fuente derivado:** los analizadores de `Email` y `URL`, y el analizador de direcciones IP que usan los dos, son traducciones de porciones de la biblioteca estándar de Go (`net/mail`, `net/url` y `net/netip`; BSD-3-Clause).

| Necesidad | Candidatas | Coste / complejidad | Funcionalidad | Licencia | Elegida |
|---|---|---|---|---|---|
| Pruebas | JUnit Jupiter **5.14.5** / 6.1.3 | Iguales para nosotros | La 6 exige plataforma 6.x; `pitest-junit5-plugin` 1.2.3 (mayo de 2025) es anterior a JUnit 6 y su compatibilidad no consta | EPL-2.0 | **5.14.5**. Pasar a la 6: `BACKLOG.md` |
| Cobertura | JaCoCo 0.8.16 | Plugin | Regla por paquete ligada a `verify` | EPL-2.0 | Sí (fijada por Javier) |
| Mutación | PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3 | Plugin; lento | Paquete a paquete | Apache-2.0 | Sí (fijada por Javier) |
| Decimales | `java.math.BigDecimal` / un porte de shopspring | JDK: cero | Equivalencia de redondeo, división y texto comprobada en el análisis (tabla en T4) | JDK | `BigDecimal` |
| Dinero | Tipo propio / JSR 354 (Moneta) / Joda-Money | Las dos últimas, fuera de la lista y con otra semántica de reparto | — | Apache-2.0 las descartadas; el tipo propio, la del proyecto | Tipo propio |
| Correo | (a) Porte traducido de `net/mail` de Go 1.27.0 / (b) validador escrito desde RFC 5322 y contrastado sólo con la tabla / Jakarta Mail / Commons Validator | (a) unas 150 líneas, más el analizador de IP compartido (§5.4.3, unas 250), más aviso de licencia; (b) mismas líneas, sin aviso, menos fiel; las otras dos, fuera de la lista y no reproducen `net/mail` | (a) reproduce a Go por construcción y la tabla lo contrasta; (b) sólo garantiza lo que esté en la tabla | **(a) BSD-3-Clause (© The Go Authors): porte traducido de `net/mail` de Go 1.27.0**; (b) la del proyecto | **(a)** |
| URL | (a) Porte traducido de `net/url` de Go 1.27.0 / (b) analizador escrito desde RFC 3986 / `java.net.URI` | (a) unas 450 líneas, más el analizador de IP compartido, más aviso; (b) `net/url.Parse` + `String()` no es RFC 3986 (reescapado propio de la ruta, consulta sin tocar, reglas de host), así que ajustarlo hasta pasar la tabla acaba leyendo el código de Go sin atribuirlo; `URI` rechaza entradas que Go acepta y no lee salidas de Go (`?q=a b`) | (a) la más fiel | **(a) BSD-3-Clause (© The Go Authors): porte traducido de `net/url` de Go 1.27.0**; `URI`, JDK | **(a)** |
| Direcciones IP (literal de dominio del correo, host entre corchetes de la URL) | (a) Porte traducido de `netip.ParseAddr` de Go 1.27.0 / (b) `java.net.InetAddress.ofLiteral` y afines del JDK | (a) unas 250 líneas más aviso; (b) cero líneas, pero no acepta ni rechaza lo mismo: el JDK admite formas de IPv4 que Go rechaza (menos de cuatro campos, según el método) y trata la zona de otro modo, y habría que envolverlo en comprobaciones hasta igualar a Go | (a) reproduce a Go por construcción | **(a) BSD-3-Clause (© The Go Authors): porte traducido de `net/netip` de Go 1.27.0**; (b) JDK | **(a)** |
| UUID v7 | Tipo propio / `java.util.UUID` | El del JDK no genera v7, acepta `1-2-3-4-5` y rechaza 32 hexadecimales y llaves | — | La del proyecto / JDK | Propio |

**Por qué (a) en correo y URL.** Pesa más la corrección (cuestionario de calidad, respuesta 3), y BSD-3-Clause es compatible con GPL-2.0: sólo obliga a conservar el aviso de copyright, las condiciones y la renuncia. Datos comprobados al escribir el plan: el Go instalado es `go1.27.0` (`go version`), el mismo `go 1.27.0` del `go.mod` de la referencia; su licencia está en el fichero `LICENSE` de la raíz de la instalación (`go env GOROOT`), tiene 27 líneas y empieza por `Copyright 2009 The Go Authors.`.

**Alcance del aviso de terceros.** El resto de portes (`checksums`, `phone`, UUID, `capitalizeWords` y todo lo demás) derivan de `karpo-fw-go`, GPL-2.0 del mismo titular, y no necesitan aviso de terceros. `GoText` implementa comportamiento observado y documentado (la lista de espacios, la forma de `%q`, el plegado), no traduce código de Go. **Si un constructor acabara traduciendo código de la biblioteca de Go** (por ejemplo `strconv.Quote` o `strings.EqualFold`) en vez de implementar la regla escrita en §5.1, ese fichero entra en el mismo régimen: cabecera y fila en `THIRD-PARTY-NOTICES.md`.

Decisiones para Javier por librerías: ninguna dependencia nueva; la presencia de código BSD-3-Clause se le comunica en §10, decisión 2.

---

## 4. Consecuencias de las decisiones (tres niveles)

**D-A. Contexto explícito sólo con valores (C1).**
1. Las firmas de `Factory`, los repositorios y `UnitOfWork` llevan `Context ctx` delante.
2. Aplicación, persistencia y HTTP crearán y derivarán contextos (`with`); la transacción vivirá bajo una `Context.Key` privada de persistencia; el código generado por Theros llevará `ctx` en cada caso de uso.
3. Cuando llegue la cancelación habrá que mapearla a la interrupción de hilos y a los tiempos de espera de JDBC; las firmas no cambian, pero los repositorios escritos antes no la observarán hasta que se revisen (`BACKLOG.md`).

**D-B. Excepciones no comprobadas; categorías selladas y abiertas hacia abajo; datos opcionales; sin envolver; con traza (C2).**
1. `spec`, `Validation` y los validadores usan `Function`/`Predicate` del JDK; ninguna firma declara `throws`. Las tareas de `approval`, `authz`, mensajería y `sqlrepo` portan sus subcentinelas y sus textos libres sin tocar la convención.
2. El compilador no obliga a tratar `NotFoundException`: la capa HTTP tendrá un único traductor con `switch` exhaustivo por categoría. Como las categorías no son finales, ese traductor ve una `PendingException` como conflicto (409) sin saber de ella, que es justo lo que hace `errors.Is` en Go; quien quiera el código específico la atrapa antes. A cambio, quien lee `kind()` o `errors()` tiene que tratar el caso vacío.
3. Rendimiento: cada validación fallida paga la traza. Un importador con millones de filas inválidas lo notará; la salida prevista es `Validation` (acumula sin lanzar hasta el final) y, si se mide que no basta, suprimir la traza en `ValidationException`. Medir pide JMH (dependencia nueva, decisión de Javier): `BACKLOG.md`.
4. Un `ValidationException` sin errores de campo (formas 2 y 3) no se puede aplanar: `Validation.merge` lo registra como un único error `invalid` con su mensaje, igual que Go trata un `fmt.Errorf("%w…", ErrValidation)` (no es un `*ValidationError`). La capa HTTP tendrá que decidir cómo presenta una validación sin campos (en Go, `problem+json` sin lista).

**D-C. Sin valores cero (C4).**
1. Los tipos de `vocab` no tienen `isZero()`; los campos opcionales son `Optional`.
2. Persistencia y Jackson mapearán `NULL`/`""`/omitido ↔ `Optional.empty()` de forma uniforme (`BACKLOG.md`); el generador de Theros debe saber qué campos son opcionales.
3. Un dato que Go guardó como cero «a medias» (una `Identification` con número vacío escrita con un literal) no es construible en Java: la lectura fallará con `ValidationException`. Más estricto a propósito (divergencia 1).

**D-D. Identificadores tipados con clases base (`UuidIdentifier`, `LongIdentifier`).**
1. Un id tipado es una clase final de una línea que hereda `equals` (por clase y valor), `hashCode`, `toString`, `isZero`.
2. `EventMeta.aggregateId` y los mensajes de `NotFound` usan `toString()` sin riesgo de imprimir `PartyId[value=…]`; a cambio no hay patrones de desestructuración sobre ids.
3. Jackson y JDBC necesitarán un serializador y un conversor por clase base (no uno por id), que crearán la instancia con el constructor `(UUID)`; el generador emite siempre la misma forma.

**D-E. Texto «como Go» en `internal.GoText`.**
1. Todo recorte, colapso, cambio de caja, longitud y orden de cadenas pasa por una clase.
2. Un dato validado en un servicio Go y en uno Java da el mismo resultado en los casos probados; las diferencias por versión de Unicode (Go 1.27.0 usa Unicode 17.0.0; el JDK 25, Unicode 16) están medidas y enumeradas en la divergencia 7: sólo afectan a lo añadido en Unicode 17.
3. Si cambia la versión de referencia de Go o el JDK sube de Unicode, sólo se revisa `GoText` y su tabla; es también donde colgar una futura batería de conformidad entre los dos frameworks.

**D-F. Correo y URL traducidos de la biblioteca estándar de Go (BSD-3-Clause), contrastados con tablas generadas con Go.**
1. Tres ficheros (unas 150, 450 y 250 líneas previstas) que son traducción de porciones de `net/mail`, `net/url` y `net/netip` de Go 1.27.0. El repositorio pasa a contener código © The Go Authors con su aviso: cabecera en cada fichero derivado, `THIRD-PARTY-NOTICES.md` y una línea en el README.
2. Son los puntos con más mutantes y más bordes; su prueba es una tabla de datos que hace de contrato entre los dos lenguajes. Quien distribuya el framework (el `jar`, o código generado por Theros que lo incluya) debe llevar consigo el aviso: cuando se publique un artefacto, `THIRD-PARTY-NOTICES.md` tendrá que ir dentro del `jar` (`BACKLOG.md`; en esta tarea no se publica nada).
3. Lo que la tabla no cubra no está garantizado, y así se escribe. Una entrada real que diverja se arregla añadiendo su fila. Si la referencia sube de versión de Go, hay que repasar las dos traducciones contra el código nuevo y actualizar la versión de la cabecera. Si Javier no quisiera código BSD en el repositorio, el cambio afecta sólo a T6 (§10, decisión 2).

**D-G. Página con `number` de 64 bits.**
1. `PageRequest.number`, `Page.number` y `Page.totalPages` son `long`; `size` es `int`; `offset()` es `long` y satura en `Long.MAX_VALUE` (= `math.MaxInt` de Go en 64 bits).
2. `TestPage` se porta literal; `OFFSET` de SQL es `bigint`.
3. Quien pagine listas en memoria estrechará con `Math.toIntExact` para `List.subList`.

**D-H. Pruebas bajo región turca.**
1. Una línea en surefire.
2. Cualquier `toUpperCase()`/`toLowerCase()`/`String.format` dependiente de la región falla en `verify`.
3. `pitest-maven` lee por defecto la configuración de surefire, así que **puede heredar ese `argLine`**, incluido el marcador `@{argLine}` del agente de JaCoCo, que fuera de `verify` puede quedar sin resolver e impedir que arranquen sus JVM. No comprobado: T0 lo comprueba y tiene la salida escrita en su brief. Si PIT acaba corriendo sin la región turca, no afecta al veredicto de mutación, y se anota.

**D-I. `Regulated` y `Temporal` con el mismo retorno no opcional.**
1. Una clase implementa las dos con un solo `validPeriod()`, respaldado por `Validity`.
2. Un agregado regulado siempre tiene periodo y origen; quien en Go dejara un `ValidPeriod{}` cero en una regla no puede hacerlo en Java (más estricto, divergencia 1).
3. Si aparece un agregado con normativa opcional, no implementará `Regulated`: expondrá un `Optional<RegulationSource>` propio. Se anota en correspondencias para el generador.

---

## 5. Diseño detallado

Notación: firmas Java abreviadas. «VE(campo/código)» = `ValidationException` con un `FieldError` de ese campo y código; **los mensajes son los de Go, literales**, y el constructor los copia del fichero de Go citado. Todos los parámetros son no nulos salvo que se diga (C4).

### 5.1 `internal.GoText` (clase final, sólo estáticos)

| Método | Semántica |
|---|---|
| `boolean isSpace(int cp)` | `unicode.IsSpace`: U+0009–U+000D, U+0020, U+0085, U+00A0, U+1680, U+2000–U+200A, U+2028, U+2029, U+202F, U+205F, U+3000. Nada más |
| `String trimSpace(String)` | `strings.TrimSpace` |
| `List<String> fields(String)`, `String collapseSpaces(String)` | `strings.Fields`; y sus campos unidos con un espacio |
| `String toUpper(String)`, `toLower(String)` | Punto de código a punto de código con `Character.toUpperCase(int)`/`toLowerCase(int)`. Nunca `String.toUpperCase` |
| `boolean equalFold(String, String)` | `strings.EqualFold`. Punto de código a punto de código (mismo número de puntos de código): dos puntos `a` y `b` son iguales si `a == b`, o si `Character.toLowerCase(Character.toUpperCase(a)) == Character.toLowerCase(Character.toUpperCase(b))`. **Excepción 1:** U+0130 y U+0131 sólo se igualan a sí mismos (sin ella, `İ`/`i` e `ı`/`I` darían cierto y Go da falso). **Excepción 2 (tres pares añadidos):** además son iguales entre sí, en los dos sentidos, U+0390 y U+1FD3; U+03B0 y U+1FE3; U+FB05 y U+FB06 (Go da cierto por la tabla de plegado simple de Unicode; la regla del JDK da falso porque ninguno de los seis cambia con `toUpperCase`/`toLowerCase` simples). Es la regla de `String.regionMatches(ignoreCase, …)` del JDK más esas dos excepciones. **Comprobado por el auditor** comparando todos los puntos de código entre Go 1.27.0 y el JDK 25.0.5: con las dos excepciones la regla coincide con `strings.EqualFold` en todo el repertorio de Unicode 16, y no hay ningún caso en que Java dé cierto y Go falso; quedan sin reproducir sólo los 28 pares de caja añadidos en Unicode 17 (divergencia 7). Los tres pares los ha confirmado la sesión que arbitra con `strings.EqualFold` (cierto los tres) |
| `int runeCount(String)` | `codePointCount` |
| `int utf8Length(String)` | Bytes UTF-8 sin crear el array |
| `int compareCodePoints(String, String)` | Orden por punto de código (= orden de bytes de Go), no `compareTo` |
| `String quote(String)` | `%q` de Go: comillas dobles; escapa `\\`, `\"`, `\a \b \f \n \r \t \v`; otros < U+0020 y U+007F como `\xNN`. Lo demás se deja (divergencia 6) |
| `boolean isControl(int cp)` | `Character.isISOControl` |

Usuarios de `equalFold`: `TextField.equalFold` (Go `spec/field.go:200`) y `Name.equalFold` (Go `vocab/name.go:48`); se llaman igual que en Go los dos (`equalsIgnoreCase` sugeriría la semántica de `String.equalsIgnoreCase`, que da cierto para `İ`/`i`). `TextField.containsFold` **no** lo usa: Go pasa los dos lados por `strings.ToLower` (`spec/field.go:205-206`), y Java por `GoText.toLower`.

**Casos obligatorios de `GoTextTest`.** Los resultados son los de Go, ejecutados en el análisis; las filas marcadas ‡ se han ejecutado al escribir esta versión con Go 1.27.0 (programa desechable fuera del repositorio, `strings.EqualFold`). Que la regla de Java dé ese mismo resultado con el JDK 25 lo confirma la propia prueba en T0: si alguna fila fallara, T0 para y lo dice, no cambia el resultado esperado.

| Operación | Entrada | Resultado |
|---|---|---|
| `isSpace` | U+0085, U+00A0, U+2007, U+202F, U+3000 | cierto |
| `isSpace` | U+001C, U+001D, U+001E, U+001F, U+200B | falso |
| `trimSpace` | `"\u00A0 x \u0085"` | `"x"` |
| `trimSpace` | `"\u001Cx"` | sin cambio |
| `collapseSpaces` | `" a \u00A0\t b "` | `"a b"` |
| `toUpper` | `"ß"` | `"ß"` |
| `toLower` | `"İ"` (U+0130) | `"i"` (un solo carácter) |
| `toLower` | `"ΟΔΟΣ"` | `"οδοσ"` (sigma final `σ`, no `ς`) |
| `equalFold` | `"İ"` (U+0130), `"i"` | falso |
| `equalFold` | `"ı"` (U+0131), `"I"` | falso |
| `equalFold` ‡ | `"İ"`, `"I"`; `"ı"`, `"i"`; `"İ"`, `"ı"` | falso las tres |
| `equalFold` ‡ | `"İ"`, `"İ"`; `"ı"`, `"ı"` | cierto las dos |
| `equalFold` | `"K"` (U+212A, kelvin), `"k"` | cierto |
| `equalFold` | `"SO-2026-001"`, `"so-2026-001"` | cierto |
| `equalFold` ‡ | `"ϴ"` (U+03F4), `"ϑ"` (U+03D1) | cierto |
| `equalFold` ‡ | `"ſ"` (U+017F), `"s"`; `"ſ"`, `"S"` | cierto las dos |
| `equalFold` ‡ | `"µ"` (U+00B5), `"μ"` (U+03BC) | cierto |
| `equalFold` ‡ | `"ς"` (U+03C2), `"σ"` (U+03C3) | cierto |
| `equalFold` ‡ | `"ẞ"` (U+1E9E), `"ß"` (U+00DF) | cierto |
| `equalFold` ‡ | `"ǅ"` (U+01C5), `"ǆ"` (U+01C6); `"ǅ"`, `"Ǆ"` (U+01C4) | cierto las dos |
| `equalFold` ‡ | `"ß"`, `"ss"` | falso (el plegado es simple: distinto número de puntos de código) |
| `equalFold` (arbitraje; ejecutado en Go 1.27.0) | U+0390 `"ΐ"`, U+1FD3 `"ΐ"`; U+03B0 `"ΰ"`, U+1FE3 `"ΰ"`; U+FB05 `"ﬅ"`, U+FB06 `"ﬆ"` (cada par en los dos órdenes; en la prueba se escriben con escapes `\u`, no con el carácter) | cierto los seis |
| `runeCount` / `utf8Length` | `"ñ"`, `"€"`, `"😀"` | 1 / 2, 1 / 3, 1 / 4 |
| `compareCodePoints` | `"\uFF5E"`, `"😀"` (U+1F600) | negativo (y `String.compareTo` da positivo: la prueba lo afirma para fijar la diferencia) |
| `quote` | `a"b` + salto de línea + `ñ` + U+0000 | `"a\"b\nñ\x00"` |
| `isControl` | U+0085, U+0000, U+007F / `a` | cierto / falso |

### 5.2 `domain.spec`

- `sealed interface Expr permits Compare, AndExpr, OrExpr, NotExpr, Const, AnyExpr, CustomExpr`.
  - `record Compare(String field, Op op, Optional<Object> value)`: el valor está vacío **si y sólo si** el operador es `IS_NULL` o `IS_NOT_NULL` (si no, `IllegalArgumentException`; más estricto que el literal de Go, divergencia 1); en `IN`/`NOT_IN` el valor es un `List<Object>` inmutable.
  - `record AndExpr(List<Expr> exprs)` (vacío = cierto), `record OrExpr(List<Expr> exprs)` (vacío = falso), `record NotExpr(Expr expr)`, `record Const(boolean value)`, `record AnyExpr(String collection, Expr where)`, `record CustomExpr(String name, List<Object> args)`. Las listas se copian con `List.copyOf`, que rechaza elementos `null`; los componentes `null` se rechazan con `Objects.requireNonNull` (divergencia 1).
- `enum Op`: las 15 constantes de `spec/expr.go:20-54`, en `UPPER_SNAKE` a partir del nombre de Go sin `Op`; `text()` y `toString()` devuelven el texto de Go: `=`, `<>`, `>`, `>=`, `<`, `<=`, `IN`, `NOT IN`, `IS NULL`, `IS NOT NULL`, `CONTAINS`, `STARTS WITH`, `ENDS WITH`, `EQUALS IGNORE CASE`, `CONTAINS IGNORE CASE`. El número no es contrato.
- `final class Exprs`: `static void walk(Expr e, Predicate<Expr> visit)` (en profundidad; si `visit` devuelve falso no baja; `spec/expr.go:102-120`) y `static String format(Expr e)` (`spec/expr.go:123-178`). `format` usa `switch` exhaustivo; texto idéntico a Go (`TRUE`/`FALSE`, `campo OP valor`, `(a AND b)`, `(a OR b)`, `NOT (…)`, `ANY col (…)`, nombre + argumentos) salvo cómo se escribe el valor: `String` → `GoText.quote`; `Boolean` y números → `String.valueOf` (`BigDecimal` → `toPlainString()`); lista → `[a, b]` con la misma regla; otro → `String.valueOf` (divergencia 5). El caso probado `(paid = true AND coupon IS NULL)` coincide.
- `interface Specification<T> { boolean isSatisfiedBy(T candidate); Expr expr(); }`.
- `final class Spec<T> implements Specification<T>` (constructor privado: `Expr` + `Predicate<T>`):
  - `static <T> Spec<T> of(Expr expr, Predicate<T> eval)` (Go `New`), `all()`, `none()`, `from(Specification<T>)` (Go `From`), `static custom(String name, Predicate<T> eval, Object... args)`.
  - `@SafeVarargs static <T> Spec<T> allOf(Specification<T>... specs)` (Go `And`) y `anyOf(...)` (Go `Or`): en Java un método estático y uno de instancia no pueden compartir firma. `static <T> Spec<T> not(Specification<T> s)`.
  - De instancia: `@SafeVarargs final Spec<T> and(Specification<T>... others)`, `or(...)`, `not()`.
  - Plegado **literal** de `spec/spec.go:93-188`: descarta `TRUE`, un `FALSE` pliega a `none()`, aplana `AndExpr` anidados, 0 partes → `all()`, 1 parte → esa parte; `or` simétrico; `not` pliega constantes y cancela la doble negación.
- `final class Fields` (fábricas; `T` se infiere): `comparable(name, Function<T,V>)`, `ordered(name, Function<T,V>)` con `V extends Comparable<? super V>`, `orderedBy(name, Function<T,V>, Comparator<? super V>)`, `text(name, Function<T,String>)`, `time(name, Function<T,Instant>)`, `optional(name, Function<T,Optional<V>>)`, `collection(name, Function<T,? extends Collection<C>>)`, `optionalTime(name, Function<T,Optional<Instant>>)`.
- Clases de campo. **Operaciones exactas** (las que faltan, faltan en Go; fuente `spec/field.go`, línea de la fábrica entre paréntesis):

| Clase Java (fábrica; línea Go) | Operaciones |
|---|---|
| `Field<T,V>` (`comparable`; 18) | `name`, `value(T)`, `eq`, `ne`, `in`, `notIn` |
| `OrderedField<T,V>` extiende `Field` (`ordered`; 65) | + `gt`, `ge`, `lt`, `le`, `between`, `asc`, `desc` |
| `CompareField<T,V>` (`orderedBy`; 117) | `name`, `eq`, `ne`, `gt`, `ge`, `lt`, `le`, `between`, `asc`, `desc`. Igualdad = comparador 0. Sin `value` ni `in` |
| `TextField<T>` extiende `OrderedField<T,String>` (`text`; 175) | + `contains`, `startsWith`, `endsWith`, `equalFold`, `containsFold` |
| `TimeField<T>` (`time`; 216) | `name`, `eq`, `after`, `atOrAfter`, `before`, `atOrBefore`, `between`, `asc`, `desc` |
| `OptionalField<T,V>` (`optional`; 272) | `name`, `isNull`, `isNotNull`, `eq`, `in` |
| `CollectionField<T,C>` (`collection`; 320) | `name`, `any()`, `any(Specification<C>)`, `none()`, `none(Specification<C>)`, `isEmpty` |
| `OptionalTimeField<T>` (`optionalTime`; 366) | `name`, `isNull`, `isNotNull`, `after`, `atOrAfter`, `before`, `atOrBefore` |

  - `Field.eq`/`ne`/`in`/`notIn` usan `Objects.equals`; `in` vacío no selecciona nada y `notIn` vacío lo selecciona todo. `in`/`notIn` reciben `Collection<? extends V>`.
  - `OrderedField` lleva un `Comparator` interno: orden natural en `ordered`, `GoText::compareCodePoints` en `text`.
  - `between` es cerrado. `TextField.containsFold` pasa los dos lados por `GoText.toLower`; `equalFold` usa `GoText.equalFold`.
  - `OptionalField` y `OptionalTimeField`: el vacío nunca cumple una comparación.
  - `CollectionField.any()` = no vacía (es `Any(nil)`); `none(where)` = `not(any(where))`; `isEmpty()` = `none()` (`spec/field.go:328-347`).
  - `asc()`/`desc()` devuelven `Order<T>` con comparador.
  - Aviso en Javadoc y fila: para `BigDecimal` se usa `orderedBy(…, Comparator.naturalOrder())` (igualdad = `compareTo == 0`), no `comparable` ni `ordered`.
- `final class Order<T>`: `field()`, `desc()`, `static <T> Order<T> of(String field, boolean desc)` (sin comparador, válido: `compare` da 0; `spec/order.go:16-18`), constructor de paquete con comparador, `int compare(T a, T b)` (invierte con `desc`), `static <T> int compareAll(List<Order<T>> orders, T a, T b)`.

### 5.3 `domain`

**Contexto.** `final class Context`: `static Context root()` (equivale a `context.Background()`); `<T> Context with(Key<T> key, T value)` devuelve otro contexto y no toca el original; `<T> Optional<T> get(Key<T> key)` busca hacia la raíz. `static final class Context.Key<T>`: `static <T> Key<T> of(String name)`, `name()`; igualdad **por identidad** (dos claves con el mismo nombre son distintas, como las claves privadas de Go). Implementación: nodo enlazado inmutable.

**Excepciones** (convención en §2.1.1). `abstract sealed class DomainException extends RuntimeException permits` las ocho, todas `public non-sealed class`. Cada una tiene **constructor público sin argumentos** (mensaje = texto del centinela) y **constructor público `(String detail)`** (mensaje = texto del centinela + `": "` + detalle). Cuatro tienen además el constructor con datos:

| Centinela (texto) | Clase Java | Constructor con datos y accesores | `getMessage()` con datos |
|---|---|---|---|
| `ErrNotFound` (`not found`) | `NotFoundException` | `(String kind, Object id)`; `Optional<String> kind()`, `Optional<String> id()` (`String.valueOf(id)`) | `kind + " " + GoText.quote(id) + " not found"` (`errors.go:43`) |
| `ErrConflict` (`conflict`) | `ConflictException` | `(String kind, Object id, long expectedVersion, String reason)`; `Optional<String> kind()`, `id()`, `reason()`; `OptionalLong expectedVersion()` | `%s %q conflict (expected version %d): %s` (`errors.go:60`) |
| `ErrValidation` (`validation failed`) | `ValidationException` | `(List<FieldError> errors)`, lista no vacía (vacía → `IllegalArgumentException`: el equivalente del literal vacío `&ValidationError{}` de Go es el constructor sin argumentos; divergencia 17); `List<FieldError> errors()` inmutable, **vacía en las formas sin datos** | `"validation failed: "` + `campo: mensaje` unidos por `"; "` (`errors.go:76-82`) |
| `ErrRuleViolation` (`business rule violated`) | `RuleViolationException` | `(String code, String message)`; `Optional<String> code()`, `Optional<String> message()` (el campo `Message` de Go; no confundir con `getMessage()`) | `código: mensaje` (`errors.go:96`) |
| `ErrUnauthorized` (`unauthorized`) | `UnauthorizedException` | — | — |
| `ErrForbidden` (`forbidden`) | `ForbiddenException` | — | — |
| `ErrInvalidIdentity` (`invalid identity`) | `InvalidIdentityException` | — | — |
| `ErrUnsupported` (`unsupported`) | `UnsupportedException` | — (no se usa `java.lang.UnsupportedOperationException`, que no es de dominio) | — |

`record FieldError(String field, String code, String message)`.

**`final class Validation`** (acumulador, mutable, no seguro entre hilos; `errors.go:104-149`). Se crea con **`new Validation()`** (constructor público sin argumentos, C6: en Go es el valor cero `var v domain.Validation`):
- `void add(String field, String code, String message)`; `boolean require(boolean ok, String field, String code, String message)` (devuelve `ok`).
- `void merge(String prefix, Exception error)`: una `ValidationException` **con errores de campo** se aplana; a cada campo se le antepone `prefix + "."` sólo si `prefix` no es vacío (`errors.go:130-132`). Cualquier otra excepción —incluida una `ValidationException` sin errores de campo— entra como `FieldError(prefix, "invalid", error.getMessage())`.
- `<T> Optional<T> attempt(String prefix, Supplier<T> action)`: ejecuta; si lanza una `DomainException` hace `merge(prefix, e)` y devuelve vacío. **Añadido** respecto a Go (divergencia 10): es la forma Java de `x, err := NewX(…); v.Merge("x", err)`. No atrapa otras excepciones.
- `boolean hasErrors()`; `Optional<ValidationException> error()` (Go `Err()`; copia la lista); `void throwIfInvalid()` (**añadido**, divergencia 10: es la forma Java de `if err := v.Err(); err != nil { return err }`).

**`@FunctionalInterface interface Validator<T> { void validate(T candidate); }`** y `@SafeVarargs static <T> void validateAll(T candidate, Validator<? super T>... validators)` (`validator.go:19-32`): junta los errores de las `ValidationException` con errores de campo y al final lanza una con todos; cualquier otra excepción (incluida una `ValidationException` sin errores de campo, que en Go no es un `*ValidationError`) sale tal cual en el momento.

**Identificadores** (`identifier.go`).
- `interface Identifier { boolean isZero(); String toString(); }` (el contrato documenta que `toString()` es el texto canónico y que `equals`/`hashCode` son por valor). `interface UUIDBacked { UUID baseUuid(); }`, `LongBacked { long baseLong(); }`, `DateBacked { LocalDate baseDate(); }`.
- `record UUID(long mostSigBits, long leastSigBits) implements Identifier, UUIDBacked`: `NIL` (el valor cero `UUID{}` de Go); `static UUID generate()` (Go `NewUUID`): v7, porte **literal** de `identifier.go:54-90` (una sección `synchronized` estática, `System.currentTimeMillis()` —no el reloj del dominio—, contador de 12 bits, 8 bytes de un `SecureRandom` compartido, avance del milisegundo al agotar el contador); `static UUID parse(String)` (`identifier.go:93-110`): llave inicial y final quitadas por separado, 36 con guiones en 8/13/18/23 o 32 hexadecimales, mayúsculas admitidas, si no `InvalidIdentityException("malformed uuid " + GoText.quote(s))`, donde `s` es **la cadena en el punto en que Go falla** (porte literal de `identifier.go:96-108`): ya sin las llaves en todos los casos; con sus guiones si falla la longitud o la posición de los guiones (`identifier.go:99`, `:104`); y **ya sin guiones** (32 caracteres) si la forma de 36 tenía los guiones bien puestos y falla por un carácter no hexadecimal (`identifier.go:101` los quita antes de `:106-107`). Caso de prueba obligatorio: `parse("{0190a5f4-zzzz-7000-8000-000000000001}")` → el detalle del mensaje es `malformed uuid "0190a5f4zzzz70008000000000000001"` (sin llaves y sin guiones), con la forma que §2.1.1 da a los mensajes de `InvalidIdentityException`; `static UUID fromBytes(byte[])` (16 o `InvalidIdentityException("uuid requires 16 bytes, got N")`); `byte[] bytes()` (copia); `toString()` 8-4-4-4-12 en minúsculas. `MustParseUUID` desaparece (C6).
- `record LongID(long value) implements Identifier, LongBacked`: `isZero()` = 0; `toString()` decimal.
- `abstract class UuidIdentifier implements Identifier, UUIDBacked` (constructor protegido `(UUID value)`) y `abstract class LongIdentifier implements Identifier, LongBacked` (`(long value)`): `equals` = misma clase exacta y mismo valor; `hashCode`; `toString()` = el del valor; `isZero()`. Sustituyen a `type PartyID struct{ domain.UUID }`.

**Entidad y agregado** (`entity.go`, `aggregate.go`).
- `interface Entity<ID extends Identifier> { ID id(); }` con `static boolean sameIdentity(Entity<?> a, Entity<?> b)`: falso si alguno es `null` (se conserva: es semántica de comparación, `entity.go:46`); cierto si `a.getClass() == b.getClass()` y `a.id().equals(b.id())`.
- `abstract class BaseEntity<ID extends Identifier> implements Entity<ID>`: constructor protegido `(ID id)`. `id.isZero()` → `InvalidIdentityException(id.getClass().getName() + " must not be zero")`; `id == null` → `InvalidIdentityException("identifier must not be zero")` (C3, divergencia 11). No redefine `equals`.
- `sealed interface AggregateRoot<ID extends Identifier> extends Entity<ID> permits BaseAggregateRoot`: `String aggregateType()`, `long version()`, `List<Event> pendingEvents()`, `void clearEvents()`, y `static void markPersisted(AggregateRoot<?> agg, long version)` (reservado a repositorios; llama a `setVersion`, de acceso de paquete).
- `abstract non-sealed class BaseAggregateRoot<ID> extends BaseEntity<ID> implements AggregateRoot<ID>`: constructor protegido `(String kind, ID id)`: `kind` vacío → `InvalidIdentityException("aggregate kind must not be empty")` **antes** de validar el id (`aggregate.go:36-45`); `isNew()` (versión 0); `protected final void raise(Event e)`; `protected final EventMeta newEventMeta()` (tipo, `id().toString()`, `version + 1`); `pendingEvents()` devuelve copia inmutable. `raise` y `newEventMeta` son `protected` (divergencia 15).

**Eventos** (`event.go`). `interface Event { String eventType(); EventMeta meta(); }`. `record EventMeta(String eventId, Instant occurredAt, Optional<String> aggregateType, Optional<String> aggregateId, OptionalLong aggregateVersion)`; `static EventMeta create()` (Go `NewEventMeta()`: `UUID.generate().toString()` y `DomainClock.now()`, sin agregado) y `static EventMeta forAggregate(String type, String id, long version)` (añadido, divergencia 10: lo que en Go hace `BaseAggregateRoot.NewEventMeta` rellenando el struct).

**Reloj** (`clock.go`). `final class DomainClock`: `static Instant now()` (Go `Now`); `static Restore set(InstantSource source)` (Go `SetClock`; guarda en `AtomicReference`; devuelve `Restore`, que repone el que había: es la función que devuelve `SetClock`); `interface Restore extends AutoCloseable { @Override void close(); }`. Para volver al del sistema: `set(InstantSource.system())` (el `SetClock(nil)` de Go).

**Sobre** (`envelope.go`). `final class Envelopes`:
- `static String clipBytes(String s, int n)`: recorta a `n` bytes UTF-8 sin partir un punto de código; `n == 0` → `""`; **`n < 0` → `IllegalArgumentException`** (Go entra en pánico en `s[:n]`, `envelope.go:10-17`; divergencia 12).
- `MAX_ENVELOPE_KEY = 64`; `static String envelopeKey(String id)`: vacío → `"no-id:" + UUID.generate()`; hasta 64 **bytes** → tal cual; más → SHA-256 en hexadecimal minúscula del UTF-8.

**Fábrica.** `@FunctionalInterface interface Factory<T, P> { T create(Context ctx, P params); }`.

**Página** (`page.go`). Constantes `DEFAULT_PAGE_SIZE = 20`, `MAX_PAGE_SIZE = 1000` en `PageRequest`.
- `record PageRequest<T>(long number, int size, List<Order<T>> sort)`: el constructor canónico **normaliza** (número < 1 → 1; tamaño ≤ 0 → 20; > 1000 → 1000) y copia `sort`; `static of(long number, int size)` y `of(long, int, List<Order<T>>)` (Go `NewPageRequest`); `long offset()`: si `number - 1 > Long.MAX_VALUE / size` → `Long.MAX_VALUE`; si no `(number - 1) * size`.
- `record Page<T>(List<T> items, long total, long number, int size, long totalPages)`: `static <T> Page<T> of(List<T> items, long total, long number, int size)` (Go `NewPage`; tamaño ≤ 0 → 20; `totalPages = (total + size - 1) / size`); `<U> Page<U> map(Function<? super T, ? extends U> fn)` (Go `MapPage`) conserva el resto.

**Repositorio y unidad de trabajo** (contratos de `repository.go:11-17, 37-47, 59-62` copiados al Javadoc en español):
- `interface ReadRepository<ID extends Identifier, T extends AggregateRoot<ID>>`: `T get(Context ctx, ID id)` (lanza `NotFoundException`; **no** devuelve `Optional`, como en Go); `List<T> find(Context ctx, Specification<T> spec, List<Order<T>> order)` y `default find(ctx, spec)` (el variádico vacío de Go); `Page<T> findPage(Context ctx, Specification<T> spec, PageRequest<T> page)`; `long count(Context ctx, Specification<T> spec)`; `boolean exists(Context ctx, Specification<T> spec)`. «Todos» es `Spec.all()`.
- `interface WriteRepository<ID, T>`: `void save(Context ctx, T agg)`, `void delete(Context ctx, T agg)`. `interface Repository<ID, T> extends ReadRepository<ID, T>, WriteRepository<ID, T>`.
- `@FunctionalInterface interface UnitOfWork { void run(Context ctx, Consumer<Context> work); }` (`do` es palabra reservada): confirma si `work` vuelve; deshace si lanza cualquier `Throwable`; las anidadas se unen a la exterior.

### 5.4 `domain.vocab`

Reglas comunes: C6 y C7; recorte, colapso, caja, longitudes y orden **siempre** con `GoText`; mensajes y códigos literales del fichero de Go; `invalid(field, code, message)` (`vocab/doc.go:23-27`) y `quote` (comillas dobles **sin escapar**, `vocab/decimal.go:57`) como ayudantes de paquete en `Vocab` (clase final de acceso de paquete).

**Qué longitud cuenta cada sitio** (en Go, `len` = bytes UTF-8 → `GoText.utf8Length`; `utf8.RuneCountInString` = puntos de código → `GoText.runeCount`; nunca `String.length()`):

| Sitio de Go | Unidad | Qué limita |
|---|---|---|
| `envelope.go:11`, `envelope.go:32` | bytes | recorte y clave del sobre (64) |
| `vocab/email.go:20` | runas | dirección entera (254) |
| `vocab/email.go:29` | bytes | parte local (64) |
| `vocab/email.go:41` | bytes | etiqueta del dominio (63) |
| `vocab/fact.go:23` | bytes | código de tipo de hecho (50) |
| `vocab/name.go:24` | runas | nombre (200) |
| `vocab/text.go:93` | runas | descripción (200) y observación (1000) |
| `vocab/tag.go:20` | runas | etiqueta (50) |
| `vocab/premises.go:41` | runas | pieza de dirección (10) |
| `vocab/iban.go:13` | bytes | IBAN (15..34); tras la validación es ASCII |
| `vocab/identification.go:99,111,122,135,168,194` | bytes | números de documento; `alnum`/`digits` exigen ASCII |
| `vocab/regulation.go:16` | bytes | subdivisión de región (1..3) |
| `vocab/phone.go:81-97` | bytes | dígitos (ASCII) |
| `vocab/checksums.go` (todas) | bytes | números ya normalizados; ASCII |

Donde la cadena ya está garantizada ASCII, bytes y `length()` coinciden, pero **la comprobación de longitud se hace antes que la de ASCII en Go** (`identification.go:99`, `regulation.go:16`): se usa `utf8Length` para que una entrada no ASCII dé el mismo veredicto.

| Go | Java | Forma | Detalle que no se ve en la firma |
|---|---|---|---|
| `Decimal` y funciones (`decimal.go`) | `BigDecimal` + `final class Decimals` | estáticos | `parse(String)`: `GoText.trimSpace`, patrón `^[+-]?(\d+(\.\d*)?|\.\d+)$`, VE(``/`decimal`) `invalid decimal number "…"`. `toPlain(d)` = `stripTrailingZeros().toPlainString()` (el `String()` de Go). `toFixed(d, places)` = `setScale(places, HALF_UP).toPlainString()` (`StringFixed`). `stringMinPlaces(d, min)` literal de `decimal.go:46-52`. `round(d, places)` = `setScale(places, HALF_UP)`. `divide(a, b)` = `a.divide(b, 16, HALF_UP)`. `equal(a, b)` = `compareTo == 0`. `intPart(d)` = `longValue()`. `DecimalFromInt` y `CompareDecimal` desaparecen (`BigDecimal.valueOf`, `compareTo`) |
| `Money` (`money.go`) | `record Money(BigDecimal amount, CurrencyCode currency)` | record con `equals`/`hashCode`/`toString` propios | `of(BigDecimal, CurrencyCode)` (moneda nula → VE(`currency/required`)); `of(String amount, String currency)` (Go `MustMoney`); `zero(currency)`; `isZeroAmount()`, `isNegative()`; `add`, `subtract` (monedas distintas → `RuleViolationException("money.currency_mismatch", "cannot combine EUR and USD")`; constante `Money.CURRENCY_MISMATCH`); `multiply(BigDecimal)` (sin redondear), `negate()`; `round()` = `Decimals.round(amount, currency.minorUnits())`; `int compare(Money)` (lanza si la moneda difiere; **no** implementa `Comparable`); `equals` = misma moneda y `compareTo == 0`, `hashCode` con `stripTrailingZeros()`; `List<Money> allocate(long... ratios)`: porte literal de `money.go:106-139` (VE(`ratios/range`), VE(`ratios/required`); `units = round().amount().movePointRight(minor).longValue()`; `n = units * r / total` con `long`, que desborda y trunca como `int64`; el resto se reparte de uno en uno desde la primera parte con ratio ≠ 0, con paso −1 si el importe es negativo); `toString()` = `toFixed(amount, minor) + " " + código`. Sin `isZero()` |
| `Percentage` (`percentage.go`) | `record Percentage(BigDecimal points)` | record con `equals`/`hashCode` numéricos | `of(BigDecimal)`, `of(String)` (Go `MustPercentage`), `ofFraction(f)` (×100); `fraction()` = `Decimals.divide(points, 100)`; `within(lo, hi)` cerrado; Go `Of(m)` → `applyTo(Money)` (choca con la fábrica `of`); `addTo(Money)`; `static BigDecimal chainedDiscount(BigDecimal... discounts)` literal de `percentage.go:43-50`; `toString()` = `toPlain(points) + "%"`. Sin límite 0–100 |
| `Date` (`date.go`) | `record Date(LocalDate value) implements Comparable<Date>, DateBacked` | record | Canónico: sólo no nulo (como `DateOf`, sin rango). `of(int year, int month, int day)`: fecha real y año 1..9999, VE(`date/calendar`) `%04d-%02d-%02d is not a valid date`. `parse(String)`: exactamente `\d{4}-\d{2}-\d{2}` y fecha real, VE(`date/format`) `expected YYYY-MM-DD, got "…"`; acepta el año 0000 como Go. `of(Instant, ZoneId)` (Go `DateOf`). `today()` (Go `Today(nil)`: UTC) y `today(ZoneId)` (Go `Today(loc)`), con `DomainClock`. `year()`, `Month month()`, `day()`; `toInstant(ZoneId)` (Go `Time(loc)`: inicio del día), `toInstant()` (Go `BaseTime`, UTC), `baseDate()`; `addDays(int)`, `addMonths(int)` (ajusta al fin de mes, `date.go:93-97`), `weekday()`, `long daysUntil(Date)` = días civiles reales (`ChronoUnit.DAYS.between`; divergencia 13), `compareTo`, `before`, `after`; `toString()` = `String.format(Locale.ROOT, "%04d-%02d-%02d", …)` (no `LocalDate.toString()`, que escribe `+10000`). `CompareDates` desaparece |
| `ValidPeriod` (`period.go`) | `record ValidPeriod(Instant from, Optional<Instant> to)` | record | Canónico valida: `from` nulo → VE(`from/required`) `start is required` (el instante 0001-01-01T00:00Z, que Go rechaza por ser su cero, en Java es válido: divergencia 16); fin anterior al inicio → VE(`to/range`) `end must not be before start`. `of(Instant from, Instant to)`, `openFrom(Instant)`, `openNow()`, `betweenDates(Date first, Date last, ZoneId)` (VE(`to/range`) `last day must not be before the first`; fin = inicio del día siguiente al último). `isOpenEnded`, `isEmpty`, `isActiveAt`, `isActive`, `hasExpiredAt`, `hasExpired`, `Optional<Duration> duration()` (valor real; divergencia 13), `overlaps` (un periodo vacío no se solapa con nada, `period.go:110-117`), `closeAt(Instant)`. Semiabierto `[from, to)`. El `equals` del record ya es `Equal` |
| `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode` | `record X(String value)` | record | Normalización y lista cerrada copiadas de `country.go:11-17`, `currency.go:16-21`, `language.go`, `regulation.go:13-24`; `CountryCode.SPAIN`; `CurrencyCode.EUR/USD/GBP`, `int minorUnits()` con las tres listas de `currency.go:24-29`; `CountryCode RegionCode.country()`. Códigos `country/iso3166`, `currency/iso4217`, `language/iso639`, `region/iso3166_2` (dos mensajes distintos, `regulation.go:17,20`) |
| `Name` (`name.go`) | `record Name(String value)` | record | Orden de errores `name/required`, `name/length` (> 200 runas), `name/format` (control); `MAX_LENGTH = 200`; `equalFold(Name)` (Go `EqualFold`, `name.go:48`, con `GoText.equalFold`); `static String capitalizeWords(String)` literal de `name.go:67-91` |
| `Description`, `Remark` (`text.go`) | `record` (String value) | record | `MAX_LENGTH` 200 y 1000; ayudante común `freeText` de paquete (`text.go:85-100`); códigos `<campo>/required`, `/length`, `/format` |
| `Tag`, `TagSet` (`tag.go`) | `record Tag(String value)`; `final class TagSet` | record / clase | `TagSet.of(String... labels)` devuelve **sólo el primer error**, como Go (`tag.go:68-70`); `ofTags(Collection<Tag>)`; `EMPTY` (el valor cero `TagSet{}` de Go); `tags()` ordenadas con `GoText.compareCodePoints` y sin repetidos; `size()` (Go `Len`), `contains`, `with`, `without`; `equals`/`hashCode`; `toString()` = `a, b, c` |
| `Email` | `record Email(String value)` | record | §5.4.1 |
| `URL` | `final class URL` | clase | §5.4.2 |
| `Phone` (`phone.go`) | `final class Phone` | clase | `of(String)`, `of(String, String defaultCallingCode)` (Go `NewPhoneWithDefault`); `callingCode()`, `nationalNumber()`; `toString()` E.164; `formatted()`; tabla de prefijos (`phone.go:16-23`) y errores literales |
| `IBAN` (`iban.go`) | `record IBAN(String value)` | record | `String country()`, `formatted()`; `iban/format`, `iban/check_digit`; módulo 97 como Go |
| `CheckDigitKeys`, `ValidCheckDigit`, `NormalizeDocumentNumber` (`checksums.go`) | `final class CheckDigits` | estáticos | `SortedSet<String> keys()` (Go no define orden); `enum CheckDigits.Result { VALID, INVALID, UNKNOWN_KEY }` para `(valid, known)`; `Result check(String key, String number)`; `normalizeDocumentNumber`. Los 13 algoritmos de `checksums.go:12-26`, literales |
| `DocumentKind` (`identification.go`) | `record DocumentKind(String value)` | record | Conjunto **abierto**, como Go, con las 6 constantes |
| `DocumentRule`, `RegisterDocumentRule` | `@FunctionalInterface interface DocumentRule { Optional<String> check(String number); }`; `final class DocumentRules { static void register(CountryCode, DocumentKind, DocumentRule) }` | — | Vacío = válido; lleno = el mensaje. Registro en `ConcurrentHashMap`. Al cargar la clase se registran **las cuatro reglas españolas** de `identification.go:43-48`: `NATIONAL_ID` → DNI, `RESIDENT_CARD` → NIE, `TAX_ID` → NIF, `SOCIAL_SECURITY` → NSS. El CIF no se registra aparte: entra por la regla del NIF (`esNIF` llama a `esCIF`) y por la clave `ES_CIF` de `CheckDigits` |
| `Identification` | `record Identification(DocumentKind kind, CountryCode country, String number)` | record | Canónico valida (país nulo → VE(`country/required`)); el **código del error es `kind.value()`** (`identification.go:62`); regla genérica 3..20 alfanuméricos (pasaporte 5..20); normalización propia: recorta, quita espacio, `-` y `.`, mayúsculas (`identification.go:53`; no quita `/` ni `+`); `toString()` = `ES/tax_id:B12345674` |
| `Actor` (`actor.go`) | `final class Actor` | clase | `Actor.SYSTEM` (id `UUID.NIL`, nombre `System`); `of(UUID partyId, String name)` recorta el nombre y acumula `partyId/required` y `name/required`; `partyId()`, `name()`, `isSystem()`; `equals`/`hashCode`; `toString()` = `Name (id)` o sólo el nombre |
| `FactReference` (`fact.go`) | `record FactReference(UUID factId, String typeCode)` | record | Canónico valida y acumula `factId/required`, `factTypeCode/required`, `factTypeCode/length` (> 50 bytes); `toString()` = `TYPE:id` |
| `Premises` (`premises.go`) | `record Premises(String number, String qualifier, String block, String portal, String staircase, String floor, String door)` | record | Sin validar en el constructor, como Go; la pieza no dada es `""` (excepción anotada a C4: es dato del propio valor); `isZero()`; `normalized()` (Go `Normalized("")`) y `normalized(String prefix)` (VE(`<prefix.>campo/length`) `too long`, > 10 runas); `MAX_PIECE = 10`; `toString()` a la española |
| `RegulationSource` (`regulation.go:65-106`) | `record RegulationSource(Name name, Optional<Description> description, List<CountryCode> countries, List<RegionCode> regions, boolean internalPolicy, Optional<Description> justification)` | record | Canónico valida `name/required`, `justification/required` (política interna sin justificar), `regions/scope`. `of(name, countries, regions, internalPolicy, Optional<Description> justification)` como Go, sin descripción; `withDescription(Description)` es la vía para darla (el constructor de Go no la fija, `regulation.go:76-92`); `appliesIn`, `appliesInRegion` |

#### 5.4.1 `Email`

Orden de `vocab/email.go:15-33`: `GoText.trimSpace`; vacío → `email/required`; más de 254 **runas** → `email/length`; gramática; parte local ≤ 64 **bytes**; dominio con ≥ 2 etiquetas no vacías, cada una ≤ 63 bytes y sin guion inicial o final; todo lo demás `email/format` `invalid e-mail "…"`; se guarda con `GoText.toLower`. `localPart()`, `domain()` (por el último `@`).

La gramática es la que `net/mail.ParseAddress` acepta **cuando devuelve la misma cadena sin nombre**: `dot-atom "@" (dot-atom | "[" literal-IP "]")`, con `atext` de RFC 5322 más todo punto de código ≥ U+0080.

**El literal de dominio no es texto libre: tiene que ser una dirección IP** (`consumeDomainLiteral`, `src/net/mail/message.go:731-777` de Go 1.27.0). Porte literal de esas líneas: entre los corchetes sólo caracteres `dtext` (`isDtext`); después, si el contenido empieza por `IPv6:`, lo que sigue tiene que ser una dirección que `net.ParseIP` acepte (cualquier IP válida **sin zona**, IPv4 incluida, porque `net.ParseIP` devuelve siempre 16 bytes); si no empieza por `IPv6:`, tiene que ser una IPv4 o una IPv6 que represente una IPv4 (`::ffff:a.b.c.d`), que es lo que significa `net.ParseIP(dtext).To4() != nil`. `net.ParseIP(s)` equivale a `netip.ParseAddr(s)` sin error y con zona vacía: en Java, `GoNetip.parseAddr` (§5.4.3). Después siguen aplicándose las reglas de `vocab/email.go` sobre el dominio completo, corchetes incluidos (dos etiquetas o más separadas por `.`, etc.), que son las que deciden el resultado final.

Resultados de Go 1.27.0 con las reglas de `vocab/email.go` (los observó el auditor; la tabla de T6a los fija y es la que manda): se rechazan `a@[a]`, `a@[-a.b]`, `a@[]`, `a@[1.2.3]`, `a@[01.2.3.4]`, `a@[::1]`, `a@[IPv6:::1]`; se aceptan `a@[1.2.3.4]` y `a@[::ffff:1.2.3.4]`. (En `net/mail` a secas, `a@[IPv6:::1]` se acepta —lo ha ejecutado la sesión que arbitra—; lo rechaza después `vocab/email.go` porque su dominio no tiene dos etiquetas.)

**Es un porte traducido** de `net/mail` de Go 1.27.0 (`consumeAddrSpec` y lo que llama: `consumeAtom`, `consumeDomainLiteral`, `isAtext`, `isDtext`, `isVchar`, `isMultibyte`, `skipSpace`/`skipCFWS` en lo que intervengan, más la comprobación de `ParseAddress` de que no sobra nada), leído del Go instalado (sólo lectura) y contrastado con la tabla de T6a. El código traducido vive en **`MailAddrSpec.java`** (clase final de acceso de paquete en `vocab`, con la cabecera de licencia que ordena T6). `Email.java` es la fachada: contiene las reglas de `vocab/email.go` (de `karpo-fw-go`), llama a `MailAddrSpec` y **no contiene código traducido de Go**, así que no lleva esa cabecera.

#### 5.4.2 `URL`

`of(String)` (`vocab/url.go:11-21`): `GoText.trimSpace`; analiza como `net/url.Parse`; exige absoluta, host no vacío y esquema `http` o `https` (Go ya pasa el esquema a minúsculas al analizar); pasa a minúsculas esquema y host; guarda la forma de `u.String()` de Go (ruta reescapada, **consulta sin tocar**); VE(`url/format`) `an absolute http(s) URL is required, got "…"`.

**Es un porte traducido** del subconjunto de `net/url` de Go 1.27.0 que interviene en `Parse` y en `String` (`src/net/url/url.go`), leído del Go instalado: `Parse` y `parse` (con `viaRequest` falso), `getScheme`, `stringContainsCTLByte`, `parseAuthority`, `validUserinfo`, `parseHost`, `validOptionalPort`, `ishex`/`unhex`, `shouldEscape`, `unescape` y `escape` en los modos que se usan (ruta, host, zona, usuario y contraseña, fragmento), `setPath`, `EscapedPath`, `validEncoded`, `setFragment`, `EscapedFragment`, `Userinfo.String` y `URL.String`. Si al traducir aparece otra función llamada desde éstas, se traduce también y se añade a la cabecera del fichero. No se traducen `Values`, `ParseQuery`, `ResolveReference`, `JoinPath`, `Redacted` ni `ParseRequestURI`.

**Host entre corchetes y puerto** (`parseHost`, `url.go:549-640`, porte literal): el contenido de los corchetes se valida con `netip.ParseAddr` (en Java, `GoNetip.parseAddr`, §5.4.3), con la zona tratada como en esas líneas (`%25` → `%` antes de analizar), y **se rechaza si es IPv4** (sólo IPv6 va entre corchetes). En `http` y `https` el puerto se toma desde el **primer** `:` del host sin corchetes: es el comportamiento por defecto de Go 1.27 (ajuste `urlstrictcolons`, `url.go:621`), el que tiene `karpo-fw-go` porque su `go.mod` declara `go 1.27.0`. El porte implementa sólo ese comportamiento por defecto; el modo antiguo (`urlstrictcolons=0`) no se porta. Resultados de Go 1.27.0, ejecutados por la sesión que arbitra con un `go.mod` en `go 1.27.0`: rechazadas `http://[1.2.3.4]/`, `http://[zz]/`, `http://h:80:90/`, `http://a:b:c/`; aceptadas, y devueltas igual por `String()`, `http://[::1]/`, `http://[::ffff:1.2.3.4]/` y `http://[fe80::1%25en0]:80/x`. **Aviso:** el mismo programa sin `go.mod` acepta `http://h:80:90/`, porque Go aplica entonces los ajustes de una versión antigua; por eso T6a exige el `go.mod`. El código traducido vive en **`GoUrl.java`** (clase final de acceso de paquete en `vocab`, con la cabecera de licencia). `URL.java` es la fachada con las reglas de `vocab/url.go` y no contiene código traducido. Accesores de `URL`: `scheme()`, `host()` (con puerto, como `URL.Host` de Go), `Optional<java.net.URI> toURI()` (vacío si el JDK no lo sabe leer). Sustituyen a `Parsed() *url.URL` (divergencia 3).

#### 5.4.3 `GoNetip` (analizador de direcciones IP, compartido por `Email` y `URL`)

**Es un porte traducido** de `netip.ParseAddr` de Go 1.27.0 (`src/net/netip/netip.go:114-343`: `ParseAddr`, `parseIPv4Fields`, `parseIPv4` y `parseIPv6`, con sus errores reducidos a «no válida»). Vive en **`GoNetip.java`** (clase final de acceso de paquete en `vocab`, con la cabecera de licencia de T6). No se porta el tipo `Addr` ni su aritmética: sólo hace falta saber si la cadena es una dirección y de qué clase.

API (acceso de paquete): `static Optional<GoNetip.Addr> parseAddr(String s)`, con `record Addr(boolean is4, boolean is4In6, String zone)`: `is4` si la cadena es IPv4 con puntos; `is4In6` si es una IPv6 que representa una IPv4 (los 80 primeros bits a cero y los 16 siguientes a uno, `Addr.Is4In6` de Go); `zone` vacía si no hay `%zona`. Reglas que el porte literal trae consigo y que las pruebas deben fijar: IPv4 exige exactamente cuatro campos decimales, cada uno ≤ 255 y **sin ceros a la izquierda** (`01.2.3.4` no vale); IPv6 admite `::` una sola vez, grupos de 1 a 4 hexadecimales, una IPv4 incrustada sólo al final, y zona tras `%` no vacía; una IPv4 no admite zona.

Cómo lo usan: el correo acepta el literal sin prefijo si `zone` está vacía y (`is4` o `is4In6`), y con prefijo `IPv6:` si `zone` está vacía (cualquier clase); la URL aplica `parseHost` tal cual (rechaza `is4` entre corchetes).

Pruebas propias de `GoNetip` (además de las filas de las tablas de T6a que pasan por él), con los resultados de `netip.ParseAddr` de Go 1.27.0 que T6a genera en un tercer fichero de datos (§6, T6a): `1.2.3.4`, `255.255.255.255`, `256.1.1.1`, `1.2.3`, `1.2.3.4.5`, `01.2.3.4`, `1..2.3`, cadena vacía, `::`, `::1`, `1::`, `1:2:3:4:5:6:7:8`, `1:2:3:4:5:6:7:8:9`, `1::2::3`, `::ffff:1.2.3.4`, `::1.2.3.4`, `1.2.3.4::`, `fe80::1%en0`, `fe80::1%`, `1.2.3.4%en0`, `12345::1`, `g::1`, `::FFFF:1.2.3.4` (mayúsculas), `:1`, `1:`.

Si al construir resulta más limpio otro reparto de ficheros, vale, con esta regla: **todo fichero que contenga código traducido de Go lleva la cabecera y figura en `THIRD-PARTY-NOTICES.md`**; los que sólo lo llaman, no.

### 5.5 `domain.traits`

- **Interfaces de lectura** (`traits/traits.go:27-47`, `validity.go:12-14`, `activation.go`, `helpers.go:36-38`, `audit.go:67-69`):
  - `Named { Name name(); }`
  - `Describable { Optional<Description> description(); }`
  - `Commentable { Optional<Remark> remark(); }`
  - `Regulated { RegulationSource regulationSource(); ValidPeriod validPeriod(); }`
  - `Temporal { ValidPeriod validPeriod(); }`
  - `Activatable { boolean isActive(); }`, `TestMarked { boolean isTest(); }`, `Snapshotter { Map<String, Object> auditSnapshot(); }`

  `Regulated.validPeriod()` y `Temporal.validPeriod()` tienen **la misma firma, no opcional**, como en Go: una clase implementa las dos con un solo método, y es coherente con `Validity`, que no tiene valor «cero». `regulationSource()` tampoco es opcional: quien es `Regulated` tiene origen.
- Los rasgos con estado son **objetos componente** (clases finales mutables, con constructor público según C6). El agregado guarda el componente en un campo y delega a mano (lo escribe el generador).
  - `Activation`: `new Activation()` (activo; el valor cero de Go), `Activation.restored(boolean active)` (Go `RestoredActivation`), `isActive()`, `boolean activate()`, `boolean deactivate()` (dicen si hubo cambio).
  - `Validity`: `new Validity(ValidPeriod)` (Go `NewValidity`); `validPeriod()`, `isValidAt(Instant)`, `isCurrentlyValid()`, `hasExpired()`, `expiresWithin(Duration d)` (cerrado: fin > ahora y fin ≤ ahora + d, `validity.go:39-43`), `boolean expireAt(Instant t)` (mismo fin → falso sin cambio; anterior al inicio → `ValidationException`), `boolean reopen()`.
  - `TestFlag`: `new TestFlag()`, `restored(boolean)` (Go `RestoredTestFlag`), `isTest()`, `markAsTest()`, `unmarkAsTest()`, `setTest(boolean)`.
  - `Audited`: `new Audited()` (sin sellar), `Audited.restored(AuditStamp)` (Go `RestoredAudit`), `Optional<AuditStamp> auditStamp()`, `Optional<Instant> createdAt()`, `Optional<Actor> createdBy()`, `modifiedAt()`, `modifiedBy()`; `stamp(Actor, Instant)` con **acceso de paquete**: el primer sello es la creación, los siguientes la modificación (`audit.go:51-57`).
- `record AuditStamp(Instant createdAt, Actor createdBy, Optional<Instant> modifiedAt, Optional<Actor> modifiedBy)`.
- `interface Auditable { Audited audited(); default Optional<AuditStamp> auditStamp() { … } static void stamp(Auditable x, Actor actor, Instant at) { … } }`. El sellado de Go se conserva porque sólo `Auditable.stamp`, dentro del paquete, puede escribir en `Audited`. Es la única interfaz que expone su componente (`audited()` es un añadido, divergencia 10).
- `record FieldChange(String field, Optional<Object> oldValue, Optional<Object> newValue)` (`new` es palabra reservada), con **`static List<FieldChange> FieldChange.diff(Map<String, ?> before, Map<String, ?> after)`** (Go `Diff`): mismo recorrido que `audit.go:79-95` (clave de `after` nueva o con valor distinto → cambio; clave sólo en `before` → baja), ordenado por campo con `GoText.compareCodePoints`. Los mapas no pueden ser `null` (se pasa `Map.of()`); un valor `null` dentro se tolera y sale como `Optional.empty()`.
- **Igualdad de valores de instantánea** (ayudante de paquete `equalValue`). **No es un porte literal** de `traits/helpers.go:12-27`, que prueba un método `Equal` por reflexión, luego `==` y, para lo no comparable, el texto de `fmt.Sprint`. Regla Java, en este orden: (1) `null` sólo iguala a `null`; (2) dos `BigDecimal` → `compareTo == 0` (es el `Equal` del decimal de Go: `10.0` y `10.00` no son un cambio); (3) el resto, `Objects.deepEquals` (el `equals` de `Money`, `Percentage`, `ValidPeriod` y `TagSet` es su `Equal` por C9; los arrays se comparan por contenido). Lo que cambia respecto a Go es el último recurso: divergencia 14.

### 5.6 Estructura de `docs/correspondencias.md`

1. **Convenciones** (C1–C15, con §2.1.1 y §2.1.2 enteros, cada una con su porqué).
2. **Correspondencias símbolo a símbolo**, una tabla por paquete: cada tipo, función y método exportado de Go → su equivalente Java o «desaparece (motivo)». La tabla de `vocab` lleva, en las filas de `Email` y `URL`, la nota de procedencia: «análisis: porte traducido de `net/mail` / `net/url` y de `net/netip` (direcciones IP) de Go 1.27.0, BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md`». Incluye también la tabla de procedencia de §5.7.
3. **Divergencias**, numeradas, con su porqué y con «reproducido / no reproducido»: las 17 de §9 y las que aparezcan al construir.
4. **Pruebas**: las 40 filas de §2.2 con el nombre final y los 9 sub-casos sin equivalente.
5. **Pendiente**: `pkg/domain/approval` (no portado); serialización JSON y de texto.

### 5.7 Procedencia de las clases contenedoras y de los métodos que no se llaman como en Go

Repasado contra §5.1–§5.5: cada símbolo Java que no se llama como uno de Go es, o un añadido de la divergencia 10, o lo de esta tabla (que va a correspondencias §2 y no es desviación).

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

---

## 6. Reparto en tareas

Un solo árbol de trabajo y un solo `target/`: **las tareas van en serie**. Lo único que puede ir en paralelo con la tarea en curso es T6a, que se hace fuera del repositorio.

Antes de cada orden de Maven, en PowerShell: `$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','Machine')` y `.\mvnw.cmd -v` debe decir Java 25 (esa ruta no se escribe en ningún fichero). Las órdenes largas, en segundo plano o con tiempo de espera amplio.

Cada tarea termina con: `.\mvnw.cmd -q verify` sin salida; PIT de su paquete ejecutado y sus supervivientes matados o explicados (§7.2); las filas de `docs/correspondencias.md` de lo que ha tocado; y **un commit** en español terminado en `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Nadie empuja ni abre la PR.

| N.º | Tarea | Depende de | Modelo / esfuerzo | Por qué ese modelo |
|---|---|---|---|---|
| T0 | Esqueleto + `internal.GoText` | — | `fable` / medio | Es donde puede fallar la cadena de herramientas con JDK 25 y hay que diagnosticar; `GoText` fija semántica sutil |
| T1 | `domain.spec` | T0 | `sonnet` / alto | Diseño cerrado en §5.2; los genéricos y el plegado piden cuidado, no invención |
| T2 | `domain` (raíz) | T1 | `sonnet` / alto | Diseño cerrado; UUID v7 es porte literal |
| T3 | `vocab` A: `Vocab`, `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode`, `RegulationSource`, `Name`, `Description`, `Remark`, `Tag`, `TagSet`, `Premises`, `Actor`, `FactReference` | T2 | `sonnet` / medio | Mecánico, con tablas copiadas |
| T4 | `vocab` B: `Decimals`, `Money`, `Percentage`, `Date`, `ValidPeriod` | T3 | `fable` / medio | Corrección numérica y de fechas: lo que más pesa en el cuestionario |
| T5 | `vocab` C: `CheckDigits`, `DocumentKind`, `DocumentRules`, `Identification`, `IBAN`, `Phone` | T4 | `sonnet` / medio | Algoritmos portados literalmente con sus pruebas |
| T6a | Tablas diferenciales de correo y URL con Go (fuera del repositorio) | — (en paralelo desde T1) | `sonnet` / medio | Generar datos |
| T6 | `vocab` D: `Email`, `URL` y los avisos de licencia | T5, T6a | `fable` / alto | Dos analizadores traducidos de la biblioteca de Go; el mayor riesgo de divergencia |
| T7 | `domain.traits` | T6 | `sonnet` / medio | Pequeño y con diseño cerrado |
| T8 | Cierre | T7 | `sonnet` / medio | Documentación y comprobación |

### Briefs

**T0 — Esqueleto y `GoText`.**
- Qué: `pom.xml` según §2.3; `src/main/java/io/github/jhermoso/karpo/fw/internal/GoText.java` según §5.1 con `GoTextTest` (la tabla de casos de §5.1, uno a uno); `docs/correspondencias.md` con la estructura de §5.6 y las convenciones C1–C15 escritas; `BACKLOG.md` con: JUnit 6, cancelación en `Context`, medir la traza de `ValidationException`, obligaciones de serialización, `approval`.
- `GoText` se escribe a partir de las reglas de §5.1, no traduciendo el código de Go (§3, «Alcance del aviso»).
- Cómo se comprueba: `.\mvnw.cmd -v` dice Java 25; `.\mvnw.cmd -q verify` sin salida; con `JAVA_HOME` sin poner, el enforcer falla nombrando la versión; PIT sobre `…fw.internal.*` arranca y deja informe en `target/pit-reports/`.
- Si una fila de `equalFold` de §5.1 no sale con la regla escrita, se para y se informa (los resultados esperados son los de Go y no se cambian).
- Si JaCoCo o surefire no funcionan con JDK 25: se para y se informa (sin cobertura no hay «hecho»).
- **Si PIT no arranca, antes de darlo por «no ejecutado» se descarta, en este orden, la configuración propia del pom:** (1) leer el error: si menciona `@{argLine}`, el agente de JaCoCo o una opción de JVM no reconocida, es la herencia de la configuración de surefire; (2) repetir con `-DparseSurefireConfig=false` y, si arranca así, dejar en la configuración de `pitest-maven` del pom `parseSurefireConfig=false` y `jvmArgs` con `-Duser.language=tr` y `-Duser.country=TR`; (3) `-Dthreads=1`; (4) la última `pitest-junit5-plugin` publicada en Maven Central. Sólo si las cuatro fallan, la mutación figura como **«no ejecutada»** en todo el encargo, con el error copiado, y se sigue. No se cambia de herramienta ni se añade ninguna dependencia. Los nombres de las opciones se confirman con la documentación de PIT 1.30.2.
- También anota en correspondencias (dato que no se conoce): si PIT corre con la región turca o con la de la máquina; y si JaCoCo cuenta como líneas los métodos generados de un `record` y el constructor privado de una clase de utilidades (se mira en `target/site/jacoco/` con `GoText`; si los cuenta, las clases de utilidades llevan su constructor privado probado por reflexión o se asume en el margen del 80 %, y se dice).

**T1 — `domain.spec`.** Qué: §5.2 completo y las 4 pruebas de `spec/spec_test.go` (§2.2). Pruebas nuevas para lo que Go no cubre: las 10 operaciones de `CompareField`; `Field.name`/`value`; `OrderedField.lt`; `TimeField.atOrAfter`/`before`/`atOrBefore`/`between`/`desc`; `OptionalField.isNotNull`/`in`; cada `name()`; `Spec.of`; `Exprs.format` de los siete nodos y de cada clase de valor (cadena con comillas, booleano, entero, `BigDecimal`, lista, `Instant`); `Exprs.walk` con corte; `Compare` con valor incoherente con el operador (negativa, en los dos sentidos); un nodo con componente `null` y una lista con elemento `null` (NPE); `in`/`notIn` vacíos; orden de `TextField` con un carácter suplementario frente a U+FF5E; `TextField.equalFold` con `ϴ`/`ϑ` (cierto) y con `İ`/`i` (falso); `Order.of` sin comparador; `none()` e `isEmpty()` de colección. Comprobación: verify; PIT `…domain.spec.*`.

**T2 — `domain`.** Qué: §5.3 completo y las 11 pruebas de `domain_test.go`. Pruebas nuevas:
- `DomainExceptionTest`: lo que pide §2.1.1 (cuatro formas × ocho categorías, subclase de prueba, `switch` exhaustivo, accesores vacíos), más los mensajes con datos con un id que lleva comillas y salto de línea, y `ValidationException(List.of())` → `IllegalArgumentException`. En `matchSentinels`, el caso de `domain_test.go:198` va con `new ValidationException()`.
- `Validation`: `merge` con prefijo vacío; `merge` de una `ValidationException` sin errores de campo (entra como `invalid`); `attempt` válida, inválida, otra `DomainException`, y una `IllegalStateException` que debe salir; `throwIfInvalid` sin errores (no lanza) y con errores; `validateAll` con una `ValidationException` de detalle libre (sale tal cual, sin juntar).
- `Context`: derivar no altera el original; clave ausente; dos claves con el mismo nombre; valor redefinido en un hijo.
- `Envelopes`: corte en mitad de un carácter de 2, 3 y 4 bytes; `n` 0; `n` negativo → `IllegalArgumentException`; clave vacía (dos llamadas dan claves distintas con prefijo `no-id:`), de 64 y de 65 bytes, con no ASCII.
- `UUID`: `fromBytes` con 15 y 17 bytes; `bytes()` no expone el array; `parse` con llaves desparejadas, guiones mal puestos y un no hexadecimal; `generate()` desde 8 hilos sin repetidos. `LongID`. Clases base de identificador (mismo valor y distinta clase → distintos).
- `BaseEntity` con id `null` (mensaje `identifier must not be zero`) y con id cero (mensaje con el nombre de la clase); `BaseAggregateRoot` con `kind` vacío e id cero a la vez (gana `kind`); `raise(null)` → NPE.
- `PageRequest.of`, `Page.map`, `UnitOfWork` como lambda, `DomainClock.set` y su `close` (también anidados). Las pruebas que cambian el reloj lo reponen con `try`-con-recursos.

Comprobación: verify; PIT de `…domain.*` excluyendo los tres subpaquetes.

**T3, T4, T5 — `vocab` A, B y C.** Qué: los tipos de su fila según §5.4, con sus pruebas de §2.2, **un caso negativo por cada código de error de cada tipo** (comprobando campo, código y mensaje), y pruebas nuevas para lo que las pruebas de Go no ejecutan:
- T3: todo `LanguageCode`; `Remark.of`; `TagSet.with`/`equals`/`hashCode`; `Actor.toString` (con y sin id); `FactReference.toString`; `RegulationSource.withDescription`; `Name.equalFold` con `ſ`/`s` (cierto) y con `ı`/`I` (falso); longitudes en el límite exacto con caracteres de varios bytes (nombre de 200 y 201 runas con `ñ`; código de hecho de 50 y 51 bytes).
- T4: `Money.subtract`/`negate`/`compare`/`amount`/`currency`/`isZeroAmount`/`isNegative`; `Percentage.points`/`toString`; `Date.year`/`month`/`day`/`after`/`baseDate`; `ValidPeriod.openNow`; y la tabla de abajo.
- T5: `CheckDigits.keys` (las 13); `Phone.formatted`; una regla registrada con un par país/tipo que ninguna otra prueba use (el registro es global).

**Tabla obligatoria de T4** (resultados de Go comprobados en el análisis con `shopspring/decimal v1.4.0`, salvo los marcados †, que se deducen de la regla documentada «el medio se aleja de cero»):

| Operación | Entrada | Resultado |
|---|---|---|
| `toPlain` | `12.50`; `1000`; `-0.0` | `12.5`; `1000` (no `1E+3`); `0` |
| `round(·, 2)` | `2.675`; `-2.675`; `2.665`†; `0.005`† | `2.68`; `-2.68`; `2.67`; `0.01` |
| `toFixed(·, 2)` | `-0.001` | `0.00` |
| `divide` + `toPlain` | 1/3; 2/3; −2/3; 21/100 | `0.3333333333333333`; `0.6666666666666667`; `-0.6666666666666667`; `0.21` |
| `intPart` | `99999999999999999999999999`; `-1.9` | `-2537764290115403777`; `-1` |
| `parse` acepta | `5.`; `.5`; `+5` | 5; 0.5; 5 |
| `stringMinPlaces(·, 2)` | `7.3750`; `5`; `19.9990` | `7.375`; `5.00`; `19.999` |
| `Money.equals` y `hashCode` | `10.0 EUR` y `10.00 EUR`; `0 EUR` y `0.00 EUR` | iguales, mismo `hashCode` |
| `Money.allocate` | importe negativo; ratios con ceros; un solo ratio; JPY (0 decimales); KWD (3 decimales) | la suma de las partes es el importe redondeado; el resto empieza en la primera parte con ratio ≠ 0 |
| `Date.parse` | `0000-01-01` / `10000-01-01`, `+2025-12-24`, `2025-2-3`, `2025-02-30` | aceptada / rechazadas con `date/format` |
| `Date.addDays(1)` | `9999-12-31` | no lanza; `toString()` de 5 dígitos de año (borde no garantizado, divergencia 8) |
| `Date.addMonths(1)` | `2024-01-31`; `2025-01-31` | `2024-02-29`; `2025-02-28` |
| `Date.today(ZoneId)` | reloj fijo a las 23:30Z, en UTC y en `Europe/Madrid` | días distintos |
| `Date.daysUntil` | dos fechas separadas 400 años | el número real de días (divergencia 13) |
| `ValidPeriod` | `from` = `Instant.parse("0001-01-01T00:00:00Z")` | válido (divergencia 16) |

Comprobación: verify. PIT de `vocab` se ejecuta al acabar cada una para ir matando lo suyo; el resultado que cuenta es el de T6.

**T6a — Tablas diferenciales.** Qué: en una carpeta temporal **fuera del repositorio**, un módulo de Go con **un `go.mod` que declara `go 1.27.0`** (el mismo que el `go.mod` de `karpo-fw-go`; sin él Go aplica ajustes `GODEBUG` de una versión antigua y `net/url` acepta puertos como `h:80:90`) y tres programas que sólo usan la biblioteca estándar (`net/mail`, `net/url`, `net/netip`, `strings`, `unicode/utf8`): dos reproducen `vocab/email.go:15-47` y `vocab/url.go:11-21` (copiadas, no importadas: no se descarga nada) y el tercero llama a `netip.ParseAddr` con las entradas de §5.4.3 e imprime `válida`, `Is4`, `Is4In6` y la zona. Para cada entrada imprimen `aceptada` y la forma normalizada. Salida: tres ficheros de datos (correo, URL e IP) (una línea por entrada, tres campos, con las entradas escapadas para que quepan en una línea) que T6 copia a `src/test/resources/io/github/jhermoso/karpo/fw/domain/vocab/`, con una cabecera que diga la versión de Go y cómo se generaron (sin rutas del equipo). Las tablas son salidas de ejecutar Go, no código derivado: no llevan aviso de copyright de Go.

Entradas mínimas de **correo** (80 o más). Lo ya observado al ejecutar Go, que la tabla debe confirmar: se aceptan `ñ@x.com`, `a@ñ.com`, `a@x_y.com`, `a@[1.2.3.4]`; se rechazan `a@b` (una sola etiqueta), `a..b@x.com`, `.a@x.com`, `a.@x.com`, `a@x.com.`, `a(c)@x.com`, `a b@x.com`, `"a b"@x.com`, `<a@x.com>`, `Name <a@x.com>`. Además: los seis inválidos de `vocab_test.go:48-61`; cada carácter de `atext` (``!#$%&'*+-/=?^_`{|}~``) en la parte local y en el dominio; literales de dominio con contenido variado (`[::1]`, `[a]`, `[]`, `[1.2.3.4`, `[-a.b]`, `[1.2.3]`, `[01.2.3.4]`, `[IPv6:::1]`, `[IPv6:1.2.3.4]`, `[IPv6:2001:db8::1.2.3.4]`, `[::ffff:1.2.3.4]`, `[1.2.3.4]` con espacio dentro, `[fe80::1%en0]`), cuyo resultado esperado es el de §5.4.1; etiquetas con guion inicial y final; parte local de 64 y 65 bytes (ASCII y con `ñ`); etiqueta de 63 y 64 bytes; dirección de 254 y 255 runas; mayúsculas (`A@X.COM` → `a@x.com`, `İ@x.com`); espacios y U+00A0 alrededor; dos `@`; sin `@`; sólo `@`; caracteres de control.

Entradas mínimas de **URL** (100 o más). Lo ya observado, a confirmar: `/a b` → `/a%20b`; `/Á` → `/%C3%81`; comillas, `<>`, `|^{}` en la ruta se reescapan; la consulta queda sin tocar (`?q=a b`, `?x=ñ`); host no ASCII admitido; `%zz`, espacio en el host y caracteres de control se rechazan; `http://` y `http:///path` dan host vacío (rechazadas); `HTTPS://Example.com/Path?q=1` → `https://example.com/Path?q=1`. Además: los cuatro inválidos de `vocab_test.go:86-95`; puerto (válido, vacío, no numérico); usuario y contraseña (con y sin caracteres a escapar); IPv6 con y sin zona, con y sin puerto, sin cerrar; las siete de §5.4.2 (`http://[1.2.3.4]/`, `http://[zz]/`, `http://[::1]/`, `http://[::ffff:1.2.3.4]/`, `http://[fe80::1%25en0]:80/x`, `http://h:80:90/`, `http://a:b:c/`) y además `http://[::1]:8080/`, `http://[::1]x/`, `http://[fe80::1%en0]/`, `http://h:/`, `http://h:0080/`; `%` válidos e inválidos en host, ruta, consulta y fragmento; fragmento con espacio y no ASCII; `%2F` y `%41` en la ruta (¿se conservan?); host vacío con puerto; `ftp://`, `mailto:`, `//host/ruta`, `/ruta`, `host.com`, cadena vacía; `http:opaco`; espacios y U+00A0 alrededor; `?` y `#` sin nada detrás; ruta con `..` y con doble barra; host con mayúsculas no ASCII (`İ`, `ß`).

Comprobación: los tres ficheros existen, cada línea tiene sus campos, y las filas de §5.4.1 y §5.4.2 dan lo que esas secciones dicen (si alguna no, se para y se informa: los resultados de Go no se cambian).

**T6 — `Email`, `URL` y los avisos de licencia.**
- Qué (código): §5.4.1 y §5.4.2; `EmailTest#email`, `URLTest#url` y dos pruebas parametrizadas que recorren las tablas de T6a. Toda fila que Java no reproduzca se arregla o, si reproducirla pide una complejidad desproporcionada, se **quita de la tabla y pasa a una divergencia** numerada en correspondencias con la entrada exacta. Tamaño previsto: `MailAddrSpec` unas 150 líneas, `GoUrl` unas 450 y `GoNetip` unas 250. Si la suma de los tres ficheros traducidos pasa de unas 1.200 líneas, para y lo dice antes de seguir. Además de las dos pruebas de tabla, `GoNetipTest` recorre el tercer fichero de T6a (§5.4.3).
- Qué (licencia), obligatorio y parte del mismo commit:
  1. **Cabecera en cada fichero Java con código traducido de Go** (previstos: `MailAddrSpec.java`, `GoUrl.java` y `GoNetip.java`; los `record`/clases de fachada `Email.java` y `URL.java` no, si no contienen código traducido). La cabecera dice: de qué paquete y versión deriva (`net/mail`, `net/url` o `net/netip` de Go 1.27.0); las funciones portadas (las de §5.4.1, §5.4.2 y §5.4.3, ajustadas a las que de verdad se tradujeron); la línea literal `Copyright 2009 The Go Authors.`; que es una traducción a Java modificada; y la remisión a `THIRD-PARTY-NOTICES.md`. Antes de escribirla se comprueba con `go version` que el Go del que se lee es 1.27.0; si fuera otro, se para y se dice.
  2. **Fichero nuevo `THIRD-PARTY-NOTICES.md` en la raíz**, con: una frase que dice qué porciones son derivadas y de qué; el texto íntegro de BSD-3-Clause **copiado del fichero `LICENSE` de la raíz de la instalación de Go (`go env GOROOT`), no escrito de memoria** (27 líneas; empieza por `Copyright 2009 The Go Authors.`); y la lista de ficheros derivados con su ruta relativa al repositorio. No se escribe la ruta de la instalación de Go en ningún fichero.
  3. **Una línea en «Licencia» de `README.md`** (hoy: «GPL-2.0, como `karpo-fw-go`. Véase `LICENSE`.»), añadida detrás: «Incluye porciones derivadas de la biblioteca estándar de Go, bajo BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md`.»
  4. La nota de procedencia en las filas de `Email` y `URL` de correspondencias §2 (§5.6) y una línea en `BACKLOG.md`: «incluir `THIRD-PARTY-NOTICES.md` en el `jar` cuando se publique un artefacto».
- Comprobación: verify; PIT de `…domain.vocab.*` completo, que es el resultado de `vocab` que se anota; `grep -rl "The Go Authors" src` devuelve exactamente los ficheros listados en `THIRD-PARTY-NOTICES.md`.

**T7 — `domain.traits`.** Qué: §5.5 y las 5 pruebas de `traits_test.go`. Pruebas nuevas: **una clase de prueba que implementa `Regulated` y `Temporal` a la vez**, respaldada por `Validity`, usada por las dos interfaces; `TestFlag.unmarkAsTest`; `Validity.isValidAt`; `expiresWithin` en sus dos bordes (fin = ahora → falso; fin = ahora + d → cierto); `Audited` sin sellar (todos los `Optional` vacíos); `Auditable.stamp` dos veces; `FieldChange.diff` con un valor `null` (a `null` y a otro valor), con `BigDecimal` de distinta escala (no es cambio), con `Money` `10.0 EUR`/`10.00 EUR` (no es cambio), con arrays de igual contenido (no es cambio), con `1` y `1L` (sí es cambio) y con `List.of(1)` frente a `List.of("1")` (sí es cambio: fija la divergencia 14). Comprobación: verify; PIT `…domain.traits.*`.

**T8 — Cierre.** Qué:
1. Ejecutar PIT de los cinco paquetes sobre el último commit y anotar por paquete mutantes generados, muertos, supervivientes, sin cobertura y con tiempo agotado, y la explicación de cada equivalente.
2. `README.md`: estado («Dominio portado»), cómo se comprueba, cobertura por paquete, estado de la mutación por paquete (con «no ejecutada» si es el caso) y enlace a `docs/correspondencias.md`.
3. Repaso de correspondencias §2 contra la fuente: en `.work/karpo-fw-go/pkg/domain` y en `spec`, `vocab`, `traits`, `grep -n "^func [A-Z]\|^func ([^)]*) [A-Z]\|^type [A-Z]\|^\t[A-Z][A-Za-z]* *=\|^var [A-Z]\|^const [A-Z]"` sobre los `.go` que no son de prueba; cada símbolo exportado tiene fila. Las 40 pruebas de §2.2 existen con ese nombre (`grep -c '^func Test'` da 11, 4, 5, 19 y 1). Correspondencias §3 tiene las 17 divergencias de §9 más las que hayan aparecido.
4. Ninguna ruta del equipo ni dato personal en los ficheros cambiados respecto a `main` (búsqueda de `C:\`, `Users` y el nombre de la máquina); ningún enlace relativo roto.
5. **Avisos de licencia:** `grep -rl "The Go Authors" src` y la lista de ficheros de `THIRD-PARTY-NOTICES.md` coinciden en los dos sentidos (todo fichero con la marca está en la lista y todo fichero de la lista existe y lleva la marca); `THIRD-PARTY-NOTICES.md` contiene el texto de la licencia (se compara con el `LICENSE` de la instalación de Go); la sección «Licencia» del README lo menciona.

Comprobación: `.\mvnw.cmd -q verify` sin salida; `git status` limpio.

---

## 7. Pruebas

### 7.1 Unitarias
Las 40 portadas (§2.2), las nuevas de cada brief y las negativas: **cada código de error de cada tipo tiene al menos una prueba que comprueba la clase de la excepción y sus datos**. Ninguna prueba depende de la configuración regional, de la zona horaria de la máquina ni del orden de ejecución; las que tocan estado global (reloj, registro de reglas) lo reponen.

### 7.2 Mutación (PIT), paquete a paquete, en segundo plano

Con `$p = 'io.github.jhermoso.karpo.fw'`, desde la raíz y con `JAVA_HOME` puesto:

```
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=$p.internal.*" "-DtargetTests=$p.internal.*"
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=$p.domain.spec.*" "-DtargetTests=$p.domain.spec.*"
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=$p.domain.*" "-DtargetTests=$p.domain.*" "-DexcludedClasses=$p.domain.spec.*,$p.domain.vocab.*,$p.domain.traits.*" "-DexcludedTestClasses=$p.domain.spec.*,$p.domain.vocab.*,$p.domain.traits.*"
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=$p.domain.vocab.*" "-DtargetTests=$p.domain.vocab.*"
.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=$p.domain.traits.*" "-DtargetTests=$p.domain.traits.*"
```

Los nombres de las opciones se confirman en T0 con la documentación de PIT 1.30.2. Criterio (FORMA-DE-TRABAJO §5 y §8): `NO_COVERAGE` cuenta como superviviente; un superviviente se mata con una prueba o se explica como equivalente diciendo por qué ningún caso observable lo distingue; `TIMED_OUT` se repite con `-DtimeoutFactor` mayor y `-Dthreads=1` y, si persiste, se enumera. Equivalentes previsibles que hay que explicar y no perseguir: el generador de UUID (ramas de contador agotado y de reloj que retrocede, no deterministas) y los cortes de rendimiento sin efecto observable.

### 7.3 Diferenciales
Las dos tablas de T6a. Junto con el hecho de que el código es traducción del de Go, son la comprobación de fidelidad de correo y URL; lo que no esté en ellas no está garantizado y así se escribe.

---

## 8. Riesgos y lo no comprobado

- Que JaCoCo 0.8.16, PIT 1.30.2 y su adaptador funcionen con bytecode de Java 25 y JUnit 5.14.5: **no comprobado**; lo resuelve T0.
- Cómo trata `pitest-maven` el `argLine` de surefire con `@{argLine}`: **no comprobado**; T0 lo comprueba con la salida escrita en su brief.
- Que un `switch` de patrones sobre una clase abstracta sellada con subclases `non-sealed` sea exhaustivo sin `default`: lo afirmo por la regla del lenguaje, sin haberlo compilado; lo confirma la prueba de T2. Si no compilara, se para y se informa: es la base de C2.
- Tiempo de PIT en `vocab`: desconocido.
- Unicode: **comprobado por el auditor del plan** comparando todos los puntos de código entre Go 1.27.0 (Unicode 17.0.0) y el JDK 25.0.5 (Unicode 16); el resultado está en la divergencia 7 y en §5.1. `isSpace` e `isControl` coinciden en todos los puntos. Lo que queda sin ejecutar en Java al escribir el plan es la tabla de `GoTextTest`: la confirma T0.
- Los dos redondeos marcados † en la tabla de T4 no se ejecutaron en Go: si T4 dispone de Go, los confirma con un programa desechable fuera del repositorio; si no, lo dice.
- El porte de `net/url` es la pieza más grande y la que más puede crecer; con `net/mail` y `net/netip` suman unas 850 líneas previstas (umbral de parada de T6: 1.200).
- Licencia: que la obligación de BSD-3-Clause se cumple con cabecera + `THIRD-PARTY-NOTICES.md` + línea en el README es la lectura del texto de la licencia (conservar aviso, condiciones y renuncia); no es asesoría jurídica. Javier queda informado (§10, decisión 2).
- Las referencias a la JLS o a *Effective Java* que lleve `docs/correspondencias.md` se escriben sin número de sección si no se tiene el texto delante.

---

## 9. Desviaciones del contrato (se informan a Javier)

Todas por la misma razón admitida: reproducir a Go añadiría complejidad innecesaria. Cada una lleva fila numerada en `docs/correspondencias.md` §3 con su porqué.

| N.º | Desviación | Por qué no se reproduce |
|---|---|---|
| 1 | **Más estricto.** (a) Los `record` validan en su constructor (`Identification`, `FactReference`, `RegulationSource`, `ValidPeriod`); `PageRequest` siempre está normalizada; `Regulated` exige origen y periodo. (b) Un `null` donde Go tolera nil (`Raise(nil)`, `Walk(nil)`, `Format(nil)`, especificación nil, `SetClock(nil)`) lanza NPE. (c) **Regla general:** todo `record` y toda clase de §5 rechaza componentes y elementos de lista `null` (`Objects.requireNonNull`, `List.copyOf`), y los literales de struct de Go admiten cualquier combinación de campos; alcanza a `AndExpr`, `OrExpr`, `NotExpr`, `AnyExpr`, `CustomExpr`, `EventMeta`, `AuditStamp`, `FieldChange` y `FieldError`, cuyas partes ausentes son `Optional` vacío, no `null`. (d) Casos con regla propia: `Compare` exige valor vacío si y sólo si el operador es `IS_NULL`/`IS_NOT_NULL` (`IllegalArgumentException`); `ValidationException(List)` rechaza la lista vacía (`IllegalArgumentException`; ver 17) | Java no tiene literales de struct ni valores cero; tolerar `null` contradice C4; un nodo `Compare` incoherente no lo construye ninguna función de `spec/field.go` y sólo podría romper a un traductor |
| 2 | `errors.Is` a través de `errors.Join` y de envolturas: sin equivalente; las excepciones de dominio no se envuelven | Un ayudante que recorra causas y suprimidas invitaría a envolver |
| 3 | `URL.Parsed()` queda en `scheme()`, `host()` y `toURI()` | Exponer todo `url.URL` es portar su API entera sin usuario |
| 4 | `spec`: `NaN` y cero negativo se comparan como en `Double.equals`/`compare`, no como en Go; `Fields.ordered` sobre `String` ordena por UTF-16 (`Fields.text` sí ordena como Go); `OrderedField` admite cualquier `Comparable` | Reproducirlo pide tratar cada tipo numérico aparte; los almacenes SQL tampoco coinciden entre sí |
| 5 | `Exprs.format` escribe los valores con formato propio, no con `%#v` | Es sintaxis de Go; su uso son trazas y mensajes |
| 6 | Mensajes: `GoText.quote` no escapa los no imprimibles fuera de ASCII como `%q`; donde Go escribe `%T` sale el nombre de clase Java | Tabla de imprimibles de Go; los nombres de tipo difieren por definición |
| 7 | **Unicode 17 frente a Unicode 16.** Go 1.27.0 usa Unicode 17.0.0 (`unicode.Version`) y el JDK 25, Unicode 16. Medido por el auditor del plan sobre todos los puntos de código: (a) `GoText.equalFold`, con sus dos excepciones (§5.1), coincide con `strings.EqualFold` en todo Unicode 16; (b) **no reproducido**, sólo lo añadido en Unicode 17: 28 pares de caja que Go convierte y pliega y Java no (U+A7CE/U+A7CF, U+A7D2/U+A7D3, U+A7D4/U+A7D5 y U+16EA0–U+16EB8 con U+16EBB–U+16ED3), que afectan a `equalFold`, `toUpper` y `toLower`; y 4.644 puntos que Go clasifica como letra y Java no, más 10 dígitos (U+11DE0–U+11DE9), que afectan a `Tag` (`unicode.IsLetter`/`IsDigit`, `vocab/tag.go:23`: una etiqueta con esos caracteres vale en Go y no en Java); (c) `isSpace` e `isControl` coinciden en todos los puntos | El JDK 25 no trae las tablas de Unicode 17; incluirlas a mano sería mantener tablas de Unicode en el framework. Desaparece sola cuando el JDK de referencia pase a Unicode 17 |
| 8 | `Date`: años fuera de 0..9999 y medianoches que no existen por cambio de hora no se garantizan iguales | Go mismo no garantiza cuál de las dos horas devuelve |
| 9 | Correo y URL: garantizado lo que está en las tablas diferenciales; lo que T6 saque de ellas, enumerado | §4 D-F |
| 10 | Añadidos sin equivalente en Go: `Validation.attempt`, `Validation.throwIfInvalid`, `UuidIdentifier`/`LongIdentifier`, `EventMeta.forAggregate`, `RegulationSource.withDescription`, `Auditable.audited()`, el paquete `internal`. (Las clases contenedoras y los métodos renombrados de §5.7 no son añadidos: corresponden a símbolos de Go) | Son la forma Java de algo que en Go hace el lenguaje (retorno de error, incrustación, literal de struct) |
| 11 | **Excepción a C3:** `BaseEntity`/`BaseAggregateRoot` no reciben `Class<ID>`; el mensaje de identidad nula toma la clase del id recibido y, si el id es `null`, dice `identifier must not be zero` (Go escribe siempre el tipo, `entity.go:34-35`) | Pedir la clase en cada constructor de entidad y agregado sólo para un mensaje de error es complejidad innecesaria |
| 12 | `Envelopes.clipBytes` con `n < 0` lanza `IllegalArgumentException`; Go entra en pánico por índice fuera de rango (`envelope.go:10-17`) | Mismo significado (error de programación), con la excepción idiomática. Reproducido en lo esencial |
| 13 | `Date.daysUntil` y `ValidPeriod.duration()` devuelven el valor real; Go pasa por `time.Duration`, que satura en unos 292 años (`date.go:103-105` da como mucho 106751 días; `period.go:102-107`) | Reproducir la saturación sería portar un límite de representación de Go; el resultado de Java es el correcto |
| 14 | `equalValue` de `FieldChange.diff`: Go usa el método `Equal` por reflexión, luego `==` y, para lo no comparable, el texto de `fmt.Sprint` (`traits/helpers.go:12-27`); Java usa `compareTo` para `BigDecimal` y `Objects.deepEquals` para el resto. Difiere con valores no comparables de distinto tipo e igual texto (`[]int{1}` y `[]string{"1"}` son iguales en Go; `List.of(1)` y `List.of("1")` no lo son en Java) con colecciones que contengan decimales de distinta escala (en Go `[]Decimal{10.0}` y `[]Decimal{10.00}` son iguales por el texto de `fmt.Sprint`; en Java `List.of(new BigDecimal("10.0"))` y `List.of(new BigDecimal("10.00"))` no lo son con `Objects.deepEquals`, comprobado por el auditor en JDK 25: `compareTo` sólo se aplica al valor suelto, no dentro de colecciones) y con tipos propios que tengan un `Equal` distinto de su `equals` | El último recurso de Go depende del formato de `fmt`; `toString()` de Java no es equivalente. Los tipos del framework cumplen C9, así que el caso normal coincide |
| 15 | `raise` y `newEventMeta` son `protected`; en Go `Raise` y `NewEventMeta` son exportados | Go no tiene `protected` y necesita exportarlos para que un agregado de otro paquete los alcance por incrustación. En v0.3.0 los llaman métodos del propio agregado (`approval/approval.go:186-267`, `pkg/testing/repotest/widget.go:78,143`, `examples/parties/domain/party.go:93-186`); `protected` dice eso mismo. Más estricto |
| 16 | `ValidPeriod` acepta `from` = 0001-01-01T00:00Z; Go lo rechaza con `from/required` porque es el valor cero de `time.Time` (`period.go:31`) | En Java la ausencia es `null` (C4), que sí da `from/required`; ese `Instant` es un valor como otro |
| 17 | Una `ValidationException` sin errores de campo se trata en `Validation.merge` y en `validateAll` como «otro error». Coincide con Go para `fmt.Errorf("%w…", ErrValidation)`; difiere sólo para un `&ValidationError{}` vacío, que Go aplanaría a nada. Además, el constructor con datos rechaza la lista vacía (`IllegalArgumentException`): el equivalente del literal vacío es el constructor sin argumentos | Java no distingue las dos cosas con una sola clase por categoría. En v0.3.0 el `ValidationError` vacío sólo lo construye un literal en `domain_test.go:198`; ningún código que no sea de prueba lo crea (`grep -rn 'ValidationError{' pkg --include=*.go`, ejecutado al escribir el plan: los otros cuatro usos —`pkg/application/pipeline/pipeline.go:34`, `pkg/application/pipeline/observed_test.go:37`, `approval/approval.go:224`, `errors.go:148`— llevan `Errors`, y `Validation.Err()` devuelve nil si no hay errores) |

Correspondencias que no cambian el contrato (fila en §2 de correspondencias, no desviación): las cuatro formas de error de §2.1.1; sufijo `Exception`; `spec.New` → `Spec.of`; funciones `And`/`Or` → `Spec.allOf`/`anyOf`; `UnitOfWork.Do` → `run`; `NewUUID` → `UUID.generate`; `Sub`/`Mul`/`Neg`/`Cmp` → `subtract`/`multiply`/`negate`/`compare`; `Percentage.Of` → `applyTo`; `Len` → `size`; `FieldChange.Old`/`New` → `oldValue`/`newValue`; `Time(loc)`/`BaseTime` → `toInstant`; `RuleViolationError.Message` → `message()`; todo lo de §5.7; y la **procedencia** de los analizadores de `Email` y `URL` (porte traducido de `net/mail` / `net/url` y `net/netip` de Go 1.27.0, BSD-3-Clause): no es divergencia de contrato, es de licencia, y va en las filas de esos dos tipos.

---

## 10. Decisiones para Javier

Las dos que este plan dejaba abiertas **ya están tomadas** (Javier, 2026-12-07, a preguntas de la sesión que lanzó el arnés):

1. **Coordenadas y paquete raíz:** `io.github.jhermoso:karpo-fw-java` y `io.github.jhermoso.karpo.fw`. Confirmadas.
2. **Código BSD-3-Clause en el repositorio:** entra. El repositorio público pasa a contener porciones BSD-3-Clause © The Go Authors: los analizadores de correo, de URL y de direcciones IP, traducidos de `net/mail`, `net/url` y `net/netip` de Go 1.27.0, con su aviso (cabecera en esos ficheros, `THIRD-PARTY-NOTICES.md` y una línea en «Licencia» del README). A Javier se le preguntó nombrando los tres paquetes.

Nada más: ninguna dependencia fuera de la lista y ninguna otra decisión irreversible. Las desviaciones de §9 se le informan, no se le preguntan.

---

## 11. Consultas al asesor

Ninguna.
