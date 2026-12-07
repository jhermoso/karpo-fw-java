## analista

- Coordenadas Maven y paquete base: no están decididos en CLAUDE.md, README.md ni en los cuestionarios, y son difíciles de cambiar una vez publicado el repositorio y generado código de Theros contra él. ¿Qué groupId, artifactId y paquete raíz deben usarse (por ejemplo io.github.jhermoso / karpo-fw / io.github.jhermoso.karpo.fw, con subpaquetes domain, domain.vocab, domain.spec y domain.traits)? ¿Es una decisión de producto o irreversible que deba subir a Javier, o puede fijarla el planificador?
- Ausencia frente a «valor cero»: en Go el valor cero con IsZero() significa «ausente» en casi todo vocab (doc.go:14) y se usa en AuditStamp.ModifiedAt/ModifiedBy, RegulationSource.Description/Justification, Remark, Money{}, Date{}, ValidPeriod{} y en UnmarshalText con texto vacío. ¿Se fija como convención del framework que en Java la ausencia se exprese con Optional en los retornos y sin admitir null en los constructores, conservando isZero() sólo donde el cero es un valor real del dominio (Identifier, UUID nulo, LongID 0), con una fila de divergencia en docs/correspondencias.md? ¿O deben conservarse instancias «cero» con isZero() en todos los tipos de valor para mantener el contrato literal?
- Nombres de concepto que chocan con el JDK: domain.UUID (java.util.UUID, que en JDK 25 no genera versión 7 y cuyo fromString es más laxo que ParseUUID), vocab.Date (java.util.Date; el equivalente semántico es java.time.LocalDate), vocab.URL (java.net.URL), vocab.Decimal (alias de shopspring; en Java, BigDecimal) y domain.Clock (java.time.Clock; la interfaz mínima equivalente es java.time.InstantSource). La regla de fidelidad pide los mismos nombres de concepto y forma idiomática. ¿Se conservan los nombres con tipos propios aunque oculten a los del JDK, se renombran, o se usan directamente los tipos del JDK donde la semántica coincide (BigDecimal por Decimal, InstantSource por Clock, ¿LocalDate por Date?) y se anota la correspondencia?

# Respuestas del asesor — tarea «dominio», consultas del analista

Comprobado en la copia fijada `.work/karpo-fw-go` (HEAD `c5a95977…`, `shopspring/decimal v1.4.0` según `go.mod`) y en `CLAUDE.md`, `README.md`, `docs/FORMA-DE-TRABAJO.md` y `docs/trabajo/dominio/00-cuestionarios.md` de este repositorio.

---

## 1. Coordenadas Maven y paquete base

**Recomendación:** las fija el planificador, no se para la tarea. Valores:

- `groupId`: `io.github.jhermoso`
- `artifactId`: `karpo-fw-java` (el nombre del repositorio)
- paquete raíz: `io.github.jhermoso.karpo.fw`, con `domain`, `domain.vocab`, `domain.spec` y `domain.traits`
- un solo módulo Maven, sin `module-info.java` en esta tarea

Se anota en `docs/correspondencias.md` como convención, y la sesión que lanza se lo cuenta a Javier en el informe de cierre como «a confirmar antes de la primera publicación o de que Theros genere código contra el framework».

**Hechos:**
- No está decidido en ningún fichero del repositorio (búsqueda de `groupId|artifactId|io.github` sin resultados).
- Hoy no hay código, ni release, ni artefacto publicado (`README.md`: «Todavía no hay código»). Cambiar las coordenadas ahora es un renombrado mecánico; deja de serlo al publicar o al generar código contra ellas.
- `io.github.<usuario>` es el espacio de nombres que Maven Central verifica automáticamente para el dueño de una cuenta de GitHub (Sonatype Central Portal, «Register a namespace»). Refleja el módulo de Go, `github.com/jhermoso/karpo-fw-go`.
- `jhermoso` ya figura en `CLAUDE.md` y `README.md` como dueño público del repositorio: no añade ningún dato personal nuevo.
- `FORMA-DE-TRABAJO.md` §7: «Las decisiones técnicas reversibles las toman los roles»; a Javier suben las de producto o las irreversibles.

**Opinión:**
- Es reversible hoy, así que no es motivo de parada, pero tiene fecha de caducidad: por eso va al informe de cierre.
- `artifactId` igual al nombre del repositorio es lo menos sorprendente, y el sufijo de lenguaje tiene precedentes cuando hay hermanos en otros lenguajes (`protobuf-java`, `selenium-java`, `stripe-java`). `karpo-fw` también vale; lo importante es fijarlo y escribirlo.
- El segmento `fw` en el paquete deja sitio a los contextos que genere Theros sin mezclarlos con el framework.
- Un solo módulo: es lo más sencillo, es como está Go, y encaja con JaCoCo por paquete y PIT paquete a paquete. La pureza del dominio se cumple sola en esta entrega porque el `pom.xml` sólo tendrá dependencias de prueba.
- Si más adelante se quiere que un consumidor del dominio no arrastre HikariCP o Jackson, partir en módulos cambiaría las coordenadas. El plan debería decir expresamente «un módulo» para que esa decisión quede visible.
- Coste casi nulo y reserva el nombre: `Automatic-Module-Name: io.github.jhermoso.karpo.fw` en el manifiesto del jar.
- La versión del artefacto es propia (por ejemplo `0.1.0-SNAPSHOT`), no la de Go.

---

## 2. Ausencia frente a «valor cero»

**Recomendación:** sí a la convención propuesta (sin instancias «cero»; `Optional` en los retornos), con cuatro precisiones que deben quedar escritas en `docs/correspondencias.md`.

1. **Criterio para saber cuándo el cero es un valor real.** Lo es si la API pública de Go lo construye o lo usa como valor válido. Es ausencia si sólo se alcanza con el literal `T{}`, `var x T` o `UnmarshalText("")`.
   - Se conserva `isZero()`: `Identifier`, `UUID` (el UUID nulo de RFC 9562 §5.9), `LongID` (0). `NewBaseEntity` lo necesita (`entity.go:33`), y `Actor.IsSystem()` es `PartyID.IsZero()` (`actor.go:33`), así que `SystemActor` sigue siendo un actor con el UUID nulo.
   - Se conserva también en `Premises`: todas sus piezas son opcionales y «ninguna pieza» es un valor legítimo (`premises.go:26`).
   - `Money`: se conservan `Zero(currency)` e `isZeroAmount()`. Desaparece `Money.isZero()` («sin moneda»), que en Java además se leería como «importe cero».
   - Pasan a ausencia con `Optional`: `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode`, `Date`, `Email`, `IBAN`, `Identification`, `Name`, `Phone`, `Tag`, `Description`, `Remark`, `URL`, `ValidPeriod`, `FactReference`, `Actor{}`.
   - El analista debe pasar este criterio tipo a tipo; yo sólo he repasado las apariciones de `IsZero` de los cuatro paquetes.

2. **Un argumento requerido que llega `null` no siempre es `NullPointerException`.**
   - Donde Go valida el cero y devuelve un error de validación, Java lanza la misma excepción de validación con el mismo campo, código y mensaje.
   - Casos vistos: `NewMoney` (`currency/required`, `money.go:23`), `NewRegulationSource` (`name/required`, `justification/required`, `regulation.go:77-80`), `NewActor` (`partyId/required`), `NewValidPeriod` (`from/required`), `NewFactReference`, `identification.go:54`.
   - Motivo: `CLAUDE.md` incluye en el contrato «validaciones y sus mensajes de error». Además, es lo que ocurre en la frontera: un campo JSON que falta es cero en Go y `null` en Java.
   - Donde Go no valida, `Objects.requireNonNull` (error de programación), con fila de divergencia.

3. **Las partes opcionales se ven en el tipo.**
   - El «coma-ok» de Go pasa a `Optional`: `ValidPeriod.To()` → `Optional<Instant>`, `Duration()` → `Optional<Duration>`.
   - Campos opcionales: `AuditStamp.ModifiedAt/ModifiedBy`, `RegulationSource.Description/Justification`.
   - `Audited.CreatedAt` es «cero hasta que se guarda por primera vez» (`audit.go:40`), así que el sello entero es opcional hasta el primer `stamp`.
   - Nunca se devuelve `null`.

4. **El formato en el cable es contrato y no se pierde.**
   - En Go, texto vacío equivale a ausente (`UnmarshalText`), `String()` de un ausente es `""`, y hay `omitzero`/`omitempty`.
   - El dominio Java no serializa (sólo JDK). La fila de correspondencias debe obligar a la tarea que traiga Jackson a mapear `""` u omitido ↔ `Optional.empty()`, igual que Go.
   - Las pruebas de Go de `UnmarshalText` vacío quedan con su línea «pendiente de la capa de serialización», no como portadas.

**Hechos:**
- `vocab/doc.go:14` fija «el valor cero significa ausente» porque Go no puede impedir el valor cero de un struct. Java sí puede: un constructor que valida hace irrepresentable la instancia inválida.
- El componente de un `record` y su accesor tienen el mismo tipo (JLS §8.10.3). Un `record` con parte opcional tiene que declararla `Optional<T>` o admitir `null` en el componente.
- Sin anotaciones de nulabilidad, un componente que admite `null` no se ve en el tipo. JSpecify y similares no están en la lista de dependencias aprobada.
- `Optional` está pensado para retornos (Javadoc de `java.util.Optional`, nota de API; *Effective Java* 3.ª ed., ítem 55; ítem 54: no devolver `null`).

**Opinión:**
- Mantener instancias cero en todos los tipos daría tres estados (`null`, cero, valor) y obligaría a cada consumidor a acordarse de comprobar. Es el coste de Go sin su motivo.
- Para las partes opcionales de un `record` veo aceptable `Optional<T>` como componente, más fábricas estáticas para no obligar a escribir `Optional.of` en cada llamada. Es discutido (el ítem 55 desaconseja `Optional` en campos), pero sin dependencia de anotaciones es la única forma de que la opcionalidad se vea en el tipo. La alternativa es una clase final con campo privado nulable y accesor `Optional`. El planificador elige una y la aplica igual en todo el framework.
- Esto es una divergencia de contrato (desaparece una operación en unos veinte tipos). Lleva fila propia, y la sesión que lanza debería mencionársela a Javier en el cierre: es una convención para todo el framework y la usará el generador de Theros.

---

## 3. Nombres que chocan con el JDK

**Recomendación — una regla y su aplicación:**

> Tipo propio con el mismo nombre cuando el tipo de Go lleva contrato propio (validación, normalización, formato o operaciones con nombre). Tipo del JDK cuando el de Go es un alias o una interfaz estructural mínima sin contrato propio.

| Go | Java | Por qué |
|---|---|---|
| `domain.UUID` | Tipo propio `domain.UUID` | Tiene contrato propio; `java.util.UUID` no lo cumple |
| `vocab.Date` | Tipo propio `vocab.Date`, que envuelve un `LocalDate` | Tiene invariante, errores y operaciones con nombre propios |
| `vocab.URL` | Tipo propio `vocab.URL`; `parsed()` devuelve `java.net.URI` | Valida y normaliza |
| `vocab.Decimal` | `java.math.BigDecimal` directamente | En Go es un alias (`type Decimal = decimal.Decimal`, `decimal.go:12`), no un tipo propio |
| `domain.Clock` | `java.time.InstantSource` como tipo del puerto | Interfaz de un solo método sin contrato propio (`clock.go:9`) |
| `time.Time`, `time.Duration`, `*time.Location`, `time.Weekday` | `Instant`, `Duration`, `ZoneId`, `DayOfWeek` | Equivalentes directos |

### UUID (hechos)
- `java.util.UUID` en JDK 25 sólo genera v4 (`randomUUID`) y v3 (`nameUUIDFromBytes`). Creo que hay un generador v7 en un JDK posterior, sin confirmar; en todo caso no daría el contador monótono de 12 bits que exige `NewUUID` (`identifier.go:59-88`).
- `fromString` acepta grupos cortos (`"1-2-3-4-5"`) y rechaza las formas de 32 hexadecimales y entre llaves que `ParseUUID` admite.
- `compareTo` de `java.util.UUID` compara los `long` con signo, que no es el orden por bytes.
- El choque de nombres es benigno: sólo `java.lang` se importa solo; un tipo del mismo paquete o un import de tipo único oculta a los import bajo demanda (JLS §6.4.1). La fricción queda en persistencia (los drivers JDBC devuelven `java.util.UUID`), donde se califica uno de los dos.
- Opinión: `record UUID(long msb, long lsb)` (sin `byte[]`, igualdad gratis; el rendimiento pesa en el cuestionario) y `Comparable` con orden sin signo. Si se añade `Comparable` o un puente a `java.util.UUID`, es un añadido al contrato y se anota.
- Portar literalmente las rarezas de `ParseUUID`: quita `{` y `}` por separado (acepta llaves desparejadas) y acepta mayúsculas.

### Date
- Opinión: aquí decide la propia regla de fidelidad («mismos nombres de concepto, mismas operaciones»). Usar `LocalDate` directamente cambia los nombres de operación (`plusDays`, `isBefore`) y pierde lo de abajo; la única excusa válida para apartarse es «complejidad innecesaria», y un `record` de unas 60 líneas no lo es.
- Hechos — lo que `LocalDate` no da solo:
  - años 1..9999 (`date.go:22`; `LocalDate` admite ±999999999);
  - errores `date/calendar` y `date/format`;
  - formato estricto `YYYY-MM-DD`: `LocalDate.parse` acepta `+10000-01-01`, y el patrón `uuuu` admite más de cuatro dígitos; conviene una guarda `\d{4}-\d{2}-\d{2}` y `LocalDate.of`.
- Hechos — coincidencias: `AddMonths` ajusta al fin de mes como `plusMonths`; `AddDays` = `plusDays`; `DaysUntil` = `ChronoUnit.DAYS.between`.
- `DateBacked.BaseDate()` puede devolver `LocalDate` en vez de la terna (año, mes, día): JDBC 4.2 lo enlaza como fecha.
- Divergencias a anotar:
  - En Go, `ParseDate("0000-01-01")` y `DateOf`/`AddDays` no pasan por la comprobación de rango de `NewDate`. Con el invariante en el constructor, Java es más estricto en esos bordes.
  - `DateOf(t)` usa la zona de `t`; `Instant` no tiene zona, así que hace falta `ZoneId` o un `ZonedDateTime`.
  - `Weekday` numera desde domingo = 0; `DayOfWeek`, desde lunes = 1.

### URL
- Hechos: `java.net.URL` no sirve como base: `equals`/`hashCode` resuelven DNS (su Javadoc) y sus constructores están obsoletos desde JDK 20.
- Riesgo de fidelidad real: `net/url` de Go tolera caracteres que `java.net.URI` rechaza. Por ejemplo, un espacio en la ruta: Go lo acepta y `String()` lo escribe como `%20`; `URI` lanza `URISyntaxException`. La validación y la cadena normalizada son observables.
- Qué hacer: portar la tabla de pruebas de Go y anotar como divergencia el resto que no se pueda garantizar sin portar `net/url`.
- Go pone en minúsculas el esquema y `Host` (con el puerto), no la ruta.

### Decimal → BigDecimal
- Opinión: las funciones sueltas (`ParseDecimal`, `MustDecimal`, `DecimalFromInt`, `StringMinPlaces`, `CompareDecimal`) van a una clase de utilidades `vocab.Decimals`, por analogía con `Objects` o `Collections`. Una clase `Decimal` que no fuera el tipo confundiría.
- Hechos — trampas de semántica, comprobadas en `decimal@v1.4.0`:
  - **Igualdad.** `BigDecimal.equals` distingue escala (`2.0` ≠ `2.00`); el `Equal` de shopspring es numérico. Si `Money` o `Percentage` son `record`, hay que redefinir `equals` con `compareTo == 0` y `hashCode` con `stripTrailingZeros()`.
  - **Texto.** `Decimal.String()` quita los ceros finales y nunca usa exponente. La prueba de Go espera `{"amount":"12.5","currency":"EUR"}` para `MustMoney("12.50","EUR")` (`vocab_test.go:143-144`), aunque el comentario de `money.go` diga `"12.50"`. En Java es `stripTrailingZeros().toPlainString()`, nunca `toString()` (que puede dar `1E+3`).
  - **Redondeo.** `Round(n)` y `StringFixed(n)` redondean el medio alejándose de cero y dejan escala `n`: `setScale(n, RoundingMode.HALF_UP)`.
  - **División.** `Div` es `DivRound(d2, 16)`, 16 decimales con el medio alejándose de cero: `divide(b, 16, RoundingMode.HALF_UP)`. Lo usa `percentage.go:25,46`. `BigDecimal.divide(b)` sin escala lanza `ArithmeticException` si el cociente no termina.
  - **Parte entera.** `IntPart()` trunca a `int64` y desborda en silencio (`Money.Allocate`); `longValueExact()` lanza. Divergencia a anotar.
  - **Análisis.** La expresión regular de `ParseDecimal` sirve tal cual en Java: `\d` es ASCII por defecto en ambos, y `BigDecimal(String)` admite `"1."`, `".5"` y `"+1"`.
- Convención transversal: `strings.TrimSpace` no equivale a `String.strip()`. Go recorta U+0085 y U+00A0; `Character.isWhitespace` excluye los espacios de no separación y U+0085. Conviene un único ayudante interno que reproduzca `unicode.IsSpace`, usado en todo `vocab`, y una fila en correspondencias.

### Clock
- Hechos:
  - `InstantSource` (JDK 17) es exactamente «fuente mínima de instantes». `java.time.Clock` la implementa, así que `Clock.systemUTC()` y `Clock.fixed(...)` sirven sin escribir dobles de prueba.
  - El método se llama `instant()`, no `now()`: fila de divergencia.
  - El reloj de Go es estado global del proceso (`atomic.Value`, `clock.go:17-35`) y eso es contrato: `domain.Now()` lo usan `Today`, `OpenPeriodNow`, `IsActive` y `HasExpired`. En Java, un `AtomicReference<InstantSource>` en una clase contenedora.
- Opinión:
  - Llamar a la clase contenedora `DomainClock` (`now()`, `set(InstantSource)`), no `Clock`. Aquí el choque sí estorba, porque `java.time.Clock` es justo lo que se pasa como argumento. El propio Go lo llama «el reloj del dominio».
  - `SetClock` devuelve una función de restauración: en Java, un `AutoCloseable` sin excepción comprobada, para usarlo con `try`-with-resources.
  - `SetClock(nil)` (vuelve al reloj del sistema) choca con «sin null»: decidirlo y anotarlo.
  - Al ser global, las pruebas que lo cambian no pueden correr en paralelo. JUnit es secuencial por defecto; que el `pom.xml` no active el paralelismo.
  - Cuando se porte `pkg/time` (fuera de alcance; su `Clock` tiene `Now`, `Since` y `Sleep`), puede ser una interfaz propia que extienda `InstantSource`.

### Comprobación que queda para el analista
El choque que sí hace daño es con `java.lang`, que se importa solo. Repasar que ningún tipo público portado se llame como uno de `java.lang` (`Record`, `Number`, `Error`, `Package`, `Module`, `Override`…). No lo he revisado tipo a tipo.

---

## Lo que no he comprobado
- Que Maven Central siga verificando `io.github.*` igual que recuerdo, y si un JDK posterior al 25 trae UUID v7: lo digo de memoria.
- El comportamiento exacto de `net/url` frente a `java.net.URI` más allá del ejemplo del espacio.
- El criterio de la consulta 2 aplicado a cada tipo: sólo he leído las apariciones de `IsZero`, no cada constructor.
- No he ejecutado nada de Maven ni de Go; todo es lectura de código.

## orquestador (por planificador)

El auditor ha suspendido 2 veces esta entrega del planificador. Da directrices concretas para que apruebe a la siguiente.

Entrega:
# Plan — tarea «dominio» (rehecho con los hallazgos del auditor)

**Este plan se basta solo.** Quien lo ejecute no tendrá el análisis: todo lo que necesita está aquí o en un fichero y línea de la copia fijada de Go, `.work/karpo-fw-go` (`git rev-parse HEAD` = `c5a95977eb10f820c9140a3533b0e0bea56355e7`, comprobado al escribirlo). Las rutas de Go sin prefijo son relativas a `.work/karpo-fw-go/pkg/domain/`; las que empiezan por `pkg/` lo son a `.work/karpo-fw-go/`. La copia fijada sólo se lee.

Para esta versión he releído `entity.go`, `errors.go`, `envelope.go`, `traits/*.go`, `vocab/period.go`, `vocab/email.go`, `vocab/url.go`, `vocab/regulation.go`, `vocab/identification.go:25-110`, `vocab/date.go:85-110`, la tabla de `spec/spec_test.go:35-86`, las firmas de `spec/field.go`, `vocab/money.go` y `vocab/percentage.go`, y todos los usos de los centinelas fuera del dominio (`grep` de `domain.Err…` en `pkg/`). **No se ha ejecutado ninguna construcción de Maven:** lo que el plan dice de JaCoCo, PIT y JUnit con JDK 25 lo confirma la tarea T0.

Qué cambia respecto a la versión anterior: la convención de errores (C2 y §5.3) admite ahora subcategorías y detalle libre; C3 enuncia cuándo no se pide `Class<T>`; `Regulated` y `Temporal` tienen la misma firma; las tablas que antes remitían al análisis están dentro; hay siete divergencias nuevas con su fila (§9, n.º 11 a 17); y cinco correcciones menores (cuatro reglas españolas, `Optional<Description>`, `FieldChange.diff`, herencia del `argLine` en PIT, caso «time eq other zone»).

---

## 1. Paquetes afectados

Paquete raíz Java: `io.github.jhermoso.karpo.fw`. Un solo módulo Maven, sin `module-info.java`.

| Paquete Java (nuevo) | Se porta de | Cómo cambia |
|---|---|---|
| `…fw.internal` | (no existe en Go) | Nuevo. Una clase `GoText` que reproduce la semántica de texto de Go que el JDK no da igual. Pública por necesidad (no hay módulos), documentada como «no es API». Sólo JDK |
| `…fw.domain.spec` | `spec/` (`expr.go`, `spec.go`, `field.go`, `order.go`) | `Expr` pasa a interfaz sellada con 7 `record`; `Op` a `enum`; `Spec` a clase final; los 8 campos tipados a clases con fábricas en `Fields`; `Order` a clase final. Depende sólo de `internal` |
| `…fw.domain` | raíz (`aggregate.go`, `clock.go`, `entity.go`, `envelope.go`, `errors.go`, `event.go`, `factory.go`, `identifier.go`, `page.go`, `repository.go`, `validator.go`, `value_object.go`) | Clases base abstractas en vez de incrustación; jerarquía sellada de excepciones; `Context` nuevo; `DomainClock`; identificadores con clases base. Depende de `spec` e `internal` |
| `…fw.domain.vocab` | `vocab/` (todos los `.go` que no son de prueba) | Tipos de valor como `record` o clase final; `BigDecimal` + `Decimals`; validadores propios de correo y URL. Depende de `domain` e `internal` |
| `…fw.domain.traits` | `traits/` (`traits.go`, `activation.go`, `validity.go`, `audit.go`, `helpers.go`) | Rasgos como objetos componente; interfaces de lectura como en Go. Depende de `domain` y `vocab` |
| — | `approval/` | No se porta. Línea «pendiente» en `docs/correspondencias.md` §5 y en `BACKLOG.md` |

Orden sin ciclos: `internal → spec → domain → vocab → traits`.

Ficheros fuera de `src/`: `pom.xml` (nuevo), `docs/correspondencias.md` (nuevo), `BACKLOG.md` (nuevo), `README.md` (estado). `CLAUDE.md` no cambia: la orden de «Comprobar» sigue siendo `.\mvnw.cmd -q verify`.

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
| C6 | **Fábricas** | `NewX(...)` y `MustX(...)` → una sola fábrica estática `X.of(...)` que lanza; `ParseX` → `X.parse`. Los `record` validan y normalizan además en su constructor canónico |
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
- **Aplicación en el dominio: ninguna firma recibe `Class<T>`.** Los cuatro usos de tipo en ejecución:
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
| `TestErrors_MatchSentinels` (192) | `DomainExceptionTest#matchSentinels` | Caso `errors.Join` (l. 199): no aplica (C2) |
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

Ninguna entra en el código del framework. Las de pruebas y construcción están todas en la lista de `CLAUDE.md`.

| Necesidad | Candidatas | Coste / complejidad | Funcionalidad | Licencia | Elegida |
|---|---|---|---|---|---|
| Pruebas | JUnit Jupiter **5.14.5** / 6.1.3 | Iguales para nosotros | La 6 exige plataforma 6.x; `pitest-junit5-plugin` 1.2.3 (mayo de 2025) es anterior a JUnit 6 y su compatibilidad no consta | EPL-2.0 | **5.14.5**. Pasar a la 6: `BACKLOG.md` |
| Cobertura | JaCoCo 0.8.16 | Plugin | Regla por paquete ligada a `verify` | EPL-2.0 | Sí (fijada por Javier) |
| Mutación | PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3 | Plugin; lento | Paquete a paquete | Apache-2.0 | Sí (fijada por Javier) |
| Decimales | `java.math.BigDecimal` / un porte de shopspring | JDK: cero | Equivalencia de redondeo, división y texto comprobada en el análisis (tabla en T4) | JDK | `BigDecimal` |
| Dinero | Tipo propio / JSR 354 (Moneta) / Joda-Money | Las dos últimas, fuera de la lista y con otra semántica de reparto | — | Apache-2.0 | Tipo propio |
| Correo | Validador propio / Jakarta Mail / Commons Validator | Fuera de la lista; no reproducen `net/mail` | — | — | Propio, contrastado con una tabla generada con Go |
| URL | Analizador propio / `java.net.URI` | `URI` rechaza entradas que Go acepta y no lee salidas de Go (`?q=a b`) | — | JDK | Propio |
| UUID v7 | Tipo propio / `java.util.UUID` | El del JDK no genera v7, acepta `1-2-3-4-5` y rechaza 32 hexadecimales y llaves | — | JDK | Propio |

Decisiones para Javier por librerías: ninguna.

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
2. Un dato validado en un servicio Go y en uno Java da el mismo resultado en los casos probados; las diferencias de versión de Unicode entre Go y el JDK 25 no están comprobadas (divergencia 7).
3. Si cambia la versión de referencia de Go o el JDK sube de Unicode, sólo se revisa `GoText` y su tabla; es también donde colgar una futura batería de conformidad entre los dos frameworks.

**D-F. Correo y URL propios, contrastados con tablas generadas con Go.**
1. Dos analizadores escritos a mano (unas 150 y 350 líneas previstas).
2. Son los puntos con más mutantes y más bordes; su prueba es una tabla de datos que hace de contrato entre los dos lenguajes.
3. Lo que la tabla no cubra no está garantizado, y así se escribe. Una entrada real que diverja se arregla añadiendo su fila.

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
| `boolean equalFold(String, String)` | Por puntos de código: iguales, o iguales tras `Character.toUpperCase`, o iguales tras `Character.toLowerCase`; **excepto** U+0130 y U+0131, que sólo se igualan a sí mismos |
| `int runeCount(String)` | `codePointCount` |
| `int utf8Length(String)` | Bytes UTF-8 sin crear el array |
| `int compareCodePoints(String, String)` | Orden por punto de código (= orden de bytes de Go), no `compareTo` |
| `String quote(String)` | `%q` de Go: comillas dobles; escapa `\\`, `\"`, `\a \b \f \n \r \t \v`; otros < U+0020 y U+007F como `\xNN`. Lo demás se deja (divergencia 6) |
| `boolean isControl(int cp)` | `Character.isISOControl` |

**Casos obligatorios de `GoTextTest`** (resultados de Go comprobados en el análisis ejecutando Go):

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
| `equalFold` | `"İ"`, `"i"` | falso |
| `equalFold` | `"ı"` (U+0131), `"I"` | falso |
| `equalFold` | `"K"` (U+212A, kelvin), `"k"` | cierto |
| `equalFold` | `"SO-2026-001"`, `"so-2026-001"` | cierto |
| `runeCount` / `utf8Length` | `"ñ"`, `"€"`, `"😀"` | 1 / 2, 1 / 3, 1 / 4 |
| `compareCodePoints` | `"\uFF5E"`, `"😀"` (U+1F600) | negativo (y `String.compareTo` da positivo: la prueba lo afirma para fijar la diferencia) |
| `quote` | `a"b` + salto de línea + `ñ` + U+0000 | `"a\"b\nñ\x00"` |
| `isControl` | U+0085, U+0000, U+007F / `a` | cierto / falso |

### 5.2 `domain.spec`

- `sealed interface Expr permits Compare, AndExpr, OrExpr, NotExpr, Const, AnyExpr, CustomExpr`.
  - `record Compare(String field, Op op, Optional<Object> value)`: el valor está vacío **si y sólo si** el operador es `IS_NULL` o `IS_NOT_NULL` (si no, `IllegalArgumentException`); en `IN`/`NOT_IN` el valor es un `List<Object>` inmutable.
  - `record AndExpr(List<Expr> exprs)` (vacío = cierto), `record OrExpr(List<Expr> exprs)` (vacío = falso), `record NotExpr(Expr expr)`, `record Const(boolean value)`, `record AnyExpr(String collection, Expr where)`, `record CustomExpr(String name, List<Object> args)`. Las listas se copian con `List.copyOf`.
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
| `ErrValidation` (`validation failed`) | `ValidationException` | `(List<FieldError> errors)`, lista no vacía (vacía → `IllegalArgumentException`); `List<FieldError> errors()` inmutable, **vacía en las formas sin datos** | `"validation failed: "` + `campo: mensaje` unidos por `"; "` (`errors.go:76-82`) |
| `ErrRuleViolation` (`business rule violated`) | `RuleViolationException` | `(String code, String message)`; `Optional<String> code()`, `Optional<String> message()` (el campo `Message` de Go; no confundir con `getMessage()`) | `código: mensaje` (`errors.go:96`) |
| `ErrUnauthorized` (`unauthorized`) | `UnauthorizedException` | — | — |
| `ErrForbidden` (`forbidden`) | `ForbiddenException` | — | — |
| `ErrInvalidIdentity` (`invalid identity`) | `InvalidIdentityException` | — | — |
| `ErrUnsupported` (`unsupported`) | `UnsupportedException` | — (no se usa `java.lang.UnsupportedOperationException`, que no es de dominio) | — |

`record FieldError(String field, String code, String message)`.

**`final class Validation`** (acumulador, mutable, no seguro entre hilos; `errors.go:104-149`):
- `void add(String field, String code, String message)`; `boolean require(boolean ok, String field, String code, String message)` (devuelve `ok`).
- `void merge(String prefix, Exception error)`: una `ValidationException` **con errores de campo** se aplana; a cada campo se le antepone `prefix + "."` sólo si `prefix` no es vacío (`errors.go:130-132`). Cualquier otra excepción —incluida una `ValidationException` sin errores de campo— entra como `FieldError(prefix, "invalid", error.getMessage())`.
- `<T> Optional<T> attempt(String prefix, Supplier<T> action)`: ejecuta; si lanza una `DomainException` hace `merge(prefix, e)` y devuelve vacío. **Añadido** respecto a Go (divergencia 10): es la forma Java de `x, err := NewX(…); v.Merge("x", err)`. No atrapa otras excepciones.
- `boolean hasErrors()`; `Optional<ValidationException> error()` (Go `Err()`; copia la lista); `void throwIfInvalid()`.

**`@FunctionalInterface interface Validator<T> { void validate(T candidate); }`** y `@SafeVarargs static <T> void validateAll(T candidate, Validator<? super T>... validators)` (`validator.go:19-32`): junta los errores de las `ValidationException` con errores de campo y al final lanza una con todos; cualquier otra excepción (incluida una `ValidationException` sin errores de campo, que en Go no es un `*ValidationError`) sale tal cual en el momento.

**Identificadores** (`identifier.go`).
- `interface Identifier { boolean isZero(); String toString(); }` (el contrato documenta que `toString()` es el texto canónico y que `equals`/`hashCode` son por valor). `interface UUIDBacked { UUID baseUuid(); }`, `LongBacked { long baseLong(); }`, `DateBacked { LocalDate baseDate(); }`.
- `record UUID(long mostSigBits, long leastSigBits) implements Identifier, UUIDBacked`: `NIL`; `static UUID generate()` (Go `NewUUID`): v7, porte **literal** de `identifier.go:54-90` (una sección `synchronized` estática, `System.currentTimeMillis()` —no el reloj del dominio—, contador de 12 bits, 8 bytes de un `SecureRandom` compartido, avance del milisegundo al agotar el contador); `static UUID parse(String)` (`identifier.go:93-110`): llave inicial y final quitadas por separado, 36 con guiones en 8/13/18/23 o 32 hexadecimales, mayúsculas admitidas, si no `InvalidIdentityException("malformed uuid " + GoText.quote(s))`; `static UUID fromBytes(byte[])` (16 o `InvalidIdentityException("uuid requires 16 bytes, got N")`); `byte[] bytes()` (copia); `toString()` 8-4-4-4-12 en minúsculas. `MustParseUUID` desaparece (C6).
- `record LongID(long value) implements Identifier, LongBacked`: `isZero()` = 0; `toString()` decimal.
- `abstract class UuidIdentifier implements Identifier, UUIDBacked` (constructor protegido `(UUID value)`) y `abstract class LongIdentifier implements Identifier, LongBacked` (`(long value)`): `equals` = misma clase exacta y mismo valor; `hashCode`; `toString()` = el del valor; `isZero()`. Sustituyen a `type PartyID struct{ domain.UUID }`.

**Entidad y agregado** (`entity.go`, `aggregate.go`).
- `interface Entity<ID extends Identifier> { ID id(); }` con `static boolean sameIdentity(Entity<?> a, Entity<?> b)`: falso si alguno es `null` (se conserva: es semántica de comparación, `entity.go:46`); cierto si `a.getClass() == b.getClass()` y `a.id().equals(b.id())`.
- `abstract class BaseEntity<ID extends Identifier> implements Entity<ID>`: constructor protegido `(ID id)`. `id.isZero()` → `InvalidIdentityException(id.getClass().getName() + " must not be zero")`; `id == null` → `InvalidIdentityException("identifier must not be zero")` (C3, divergencia 11). No redefine `equals`.
- `sealed interface AggregateRoot<ID extends Identifier> extends Entity<ID> permits BaseAggregateRoot`: `String aggregateType()`, `long version()`, `List<Event> pendingEvents()`, `void clearEvents()`, y `static void markPersisted(AggregateRoot<?> agg, long version)` (reservado a repositorios; llama a `setVersion`, de acceso de paquete).
- `abstract non-sealed class BaseAggregateRoot<ID> extends BaseEntity<ID> implements AggregateRoot<ID>`: constructor protegido `(String kind, ID id)`: `kind` vacío → `InvalidIdentityException("aggregate kind must not be empty")` **antes** de validar el id (`aggregate.go:36-45`); `isNew()` (versión 0); `protected final void raise(Event e)`; `protected final EventMeta newEventMeta()` (tipo, `id().toString()`, `version + 1`); `pendingEvents()` devuelve copia inmutable. `raise` y `newEventMeta` son `protected` (divergencia 15).

**Eventos** (`event.go`). `interface Event { String eventType(); EventMeta meta(); }`. `record EventMeta(String eventId, Instant occurredAt, Optional<String> aggregateType, Optional<String> aggregateId, OptionalLong aggregateVersion)`; `static EventMeta create()` (Go `NewEventMeta()`: `UUID.generate().toString()` y `DomainClock.now()`, sin agregado) y `static EventMeta forAggregate(String type, String id, long version)`.

**Reloj** (`clock.go`). `final class DomainClock`: `static Instant now()`; `static Restore set(InstantSource source)` (guarda en `AtomicReference`; devuelve `Restore`, que repone el que había); `interface Restore extends AutoCloseable { @Override void close(); }`. Para volver al del sistema: `set(InstantSource.system())` (el `SetClock(nil)` de Go).

**Sobre** (`envelope.go`). `final class Envelopes`:
- `static String clipBytes(String s, int n)`: recorta a `n` bytes UTF-8 sin partir un punto de código; `n == 0` → `""`; **`n < 0` → `IllegalArgumentException`** (Go entra en pánico en `s[:n]`, `envelope.go:10-17`; divergencia 12).
- `MAX_ENVELOPE_KEY = 64`; `static String envelopeKey(String id)`: vacío → `"no-id:" + UUID.generate()`; hasta 64 **bytes** → tal cual; más → SHA-256 en hexadecimal minúscula del UTF-8.

**Fábrica.** `@FunctionalInterface interface Factory<T, P> { T create(Context ctx, P params); }`.

**Página** (`page.go`). Constantes `DEFAULT_PAGE_SIZE = 20`, `MAX_PAGE_SIZE = 1000` en `PageRequest`.
- `record PageRequest<T>(long number, int size, List<Order<T>> sort)`: el constructor canónico **normaliza** (número < 1 → 1; tamaño ≤ 0 → 20; > 1000 → 1000) y copia `sort`; `static of(long number, int size)` y `of(long, int, List<Order<T>>)`; `long offset()`: si `number - 1 > Long.MAX_VALUE / size` → `Long.MAX_VALUE`; si no `(number - 1) * size`.
- `record Page<T>(List<T> items, long total, long number, int size, long totalPages)`: `static <T> Page<T> of(List<T> items, long total, long number, int size)` (tamaño ≤ 0 → 20; `totalPages = (total + size - 1) / size`); `<U> Page<U> map(Function<? super T, ? extends U> fn)` conserva el resto.

**Repositorio y unidad de trabajo** (contratos de `repository.go:11-17, 37-47, 59-62` copiados al Javadoc en español):
- `interface ReadRepository<ID extends Identifier, T extends AggregateRoot<ID>>`: `T get(Context ctx, ID id)` (lanza `NotFoundException`; **no** devuelve `Optional`, como en Go); `List<T> find(Context ctx, Specification<T> spec, List<Order<T>> order)` y `default find(ctx, spec)`; `Page<T> findPage(Context ctx, Specification<T> spec, PageRequest<T> page)`; `long count(Context ctx, Specification<T> spec)`; `boolean exists(Context ctx, Specification<T> spec)`. «Todos» es `Spec.all()`.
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
| `Date` (`date.go`) | `record Date(LocalDate value) implements Comparable<Date>, DateBacked` | record | Canónico: sólo no nulo (como `DateOf`, sin rango). `of(int year, int month, int day)`: fecha real y año 1..9999, VE(`date/calendar`) `%04d-%02d-%02d is not a valid date`. `parse(String)`: exactamente `\d{4}-\d{2}-\d{2}` y fecha real, VE(`date/format`) `expected YYYY-MM-DD, got "…"`; acepta el año 0000 como Go. `of(Instant, ZoneId)` (Go `DateOf`). `today()` (UTC) y `today(ZoneId)`, con `DomainClock`. `year()`, `Month month()`, `day()`; `toInstant(ZoneId)` (Go `Time(loc)`: inicio del día), `toInstant()` (Go `BaseTime`, UTC), `baseDate()`; `addDays(int)`, `addMonths(int)` (ajusta al fin de mes, `date.go:93-97`), `weekday()`, `long daysUntil(Date)` = días civiles reales (`ChronoUnit.DAYS.between`; divergencia 13), `compareTo`, `before`, `after`; `toString()` = `String.format(Locale.ROOT, "%04d-%02d-%02d", …)` (no `LocalDate.toString()`, que escribe `+10000`). `CompareDates` desaparece |
| `ValidPeriod` (`period.go`) | `record ValidPeriod(Instant from, Optional<Instant> to)` | record | Canónico valida: `from` nulo → VE(`from/required`) `start is required` (el instante 0001-01-01T00:00Z, que Go rechaza por ser su cero, en Java es válido: divergencia 16); fin anterior al inicio → VE(`to/range`) `end must not be before start`. `of(Instant from, Instant to)`, `openFrom(Instant)`, `openNow()`, `betweenDates(Date first, Date last, ZoneId)` (VE(`to/range`) `last day must not be before the first`; fin = inicio del día siguiente al último). `isOpenEnded`, `isEmpty`, `isActiveAt`, `isActive`, `hasExpiredAt`, `hasExpired`, `Optional<Duration> duration()` (valor real; divergencia 13), `overlaps` (un periodo vacío no se solapa con nada, `period.go:110-117`), `closeAt(Instant)`. Semiabierto `[from, to)`. El `equals` del record ya es `Equal` |
| `CountryCode`, `CurrencyCode`, `LanguageCode`, `RegionCode` | `record X(String value)` | record | Normalización y lista cerrada copiadas de `country.go:11-17`, `currency.go:16-21`, `language.go`, `regulation.go:13-24`; `CountryCode.SPAIN`; `CurrencyCode.EUR/USD/GBP`, `int minorUnits()` con las tres listas de `currency.go:24-29`; `CountryCode RegionCode.country()`. Códigos `country/iso3166`, `currency/iso4217`, `language/iso639`, `region/iso3166_2` (dos mensajes distintos, `regulation.go:17,20`) |
| `Name` (`name.go`) | `record Name(String value)` | record | Orden de errores `name/required`, `name/length` (> 200 runas), `name/format` (control); `MAX_LENGTH = 200`; `equalsIgnoreCase(Name)` (Go `EqualFold`, `name.go:48`, con `GoText.equalFold`); `static String capitalizeWords(String)` literal de `name.go:67-91` |
| `Description`, `Remark` (`text.go`) | `record` (String value) | record | `MAX_LENGTH` 200 y 1000; ayudante común `freeText` de paquete (`text.go:85-100`); códigos `<campo>/required`, `/length`, `/format` |
| `Tag`, `TagSet` (`tag.go`) | `record Tag(String value)`; `final class TagSet` | record / clase | `TagSet.of(String... labels)` devuelve **sólo el primer error**, como Go (`tag.go:68-70`); `ofTags(Collection<Tag>)`; `EMPTY`; `tags()` ordenadas con `GoText.compareCodePoints` y sin repetidos; `size()` (Go `Len`), `contains`, `with`, `without`; `equals`/`hashCode`; `toString()` = `a, b, c` |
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

La gramática es la que `net/mail.ParseAddress` acepta **cuando devuelve la misma cadena sin nombre**: `dot-atom "@" (dot-atom | literal de dominio)`, con `atext` de RFC 5322 más todo punto de código ≥ U+0080. Es una implementación propia, escrita desde RFC 5322 y contrastada con la tabla de T6a.

#### 5.4.2 `URL`

`of(String)` (`vocab/url.go:11-21`): `GoText.trimSpace`; analiza como `net/url.Parse`; exige absoluta, host no vacío y esquema `http` o `https` (Go ya pasa el esquema a minúsculas al analizar); pasa a minúsculas esquema y host; guarda la forma de `u.String()` de Go (ruta reescapada, **consulta sin tocar**); VE(`url/format`) `an absolute http(s) URL is required, got "…"`.

Implementación propia del subconjunto de `net/url` que interviene (`Parse`, `getScheme`, `parseAuthority`, `parseHost`, `unescape`/`shouldEscape`/`escape` en los modos de ruta, host, usuario y fragmento, `EscapedPath`, `String`), escrita a partir de la especificación observada y contrastada con la tabla de T6a. Accesores: `scheme()`, `host()` (con puerto, como `URL.Host` de Go), `Optional<java.net.URI> toURI()` (vacío si el JDK no lo sabe leer). Sustituyen a `Parsed() *url.URL` (divergencia 3).

### 5.5 `domain.traits`

- **Interfaces de lectura** (`traits/traits.go:27-47`, `validity.go:12-14`, `activation.go`, `helpers.go:36-38`, `audit.go:67-69`):
  - `Named { Name name(); }`
  - `Describable { Optional<Description> description(); }`
  - `Commentable { Optional<Remark> remark(); }`
  - `Regulated { RegulationSource regulationSource(); ValidPeriod validPeriod(); }`
  - `Temporal { ValidPeriod validPeriod(); }`
  - `Activatable { boolean isActive(); }`, `TestMarked { boolean isTest(); }`, `Snapshotter { Map<String, Object> auditSnapshot(); }`

  `Regulated.validPeriod()` y `Temporal.validPeriod()` tienen **la misma firma, no opcional**, como en Go: una clase implementa las dos con un solo método, y es coherente con `Validity`, que no tiene valor «cero». `regulationSource()` tampoco es opcional: quien es `Regulated` tiene origen.
- Los rasgos con estado son **objetos componente** (clases finales mutables). El agregado guarda el componente en un campo y delega a mano (lo escribe el generador).
  - `Activation`: `new Activation()` (activo), `Activation.restored(boolean active)`, `isActive()`, `boolean activate()`, `boolean deactivate()` (dicen si hubo cambio).
  - `Validity`: `new Validity(ValidPeriod)`; `validPeriod()`, `isValidAt(Instant)`, `isCurrentlyValid()`, `hasExpired()`, `expiresWithin(Duration d)` (cerrado: fin > ahora y fin ≤ ahora + d, `validity.go:39-43`), `boolean expireAt(Instant t)` (mismo fin → falso sin cambio; anterior al inicio → `ValidationException`), `boolean reopen()`.
  - `TestFlag`: `new TestFlag()`, `restored(boolean)`, `isTest()`, `markAsTest()`, `unmarkAsTest()`, `setTest(boolean)`.
  - `Audited`: `new Audited()` (sin sellar), `Audited.restored(AuditStamp)`, `Optional<AuditStamp> auditStamp()`, `Optional<Instant> createdAt()`, `Optional<Actor> createdBy()`, `modifiedAt()`, `modifiedBy()`; `stamp(Actor, Instant)` con **acceso de paquete**: el primer sello es la creación, los siguientes la modificación (`audit.go:51-57`).
- `record AuditStamp(Instant createdAt, Actor createdBy, Optional<Instant> modifiedAt, Optional<Actor> modifiedBy)`.
- `interface Auditable { Audited audited(); default Optional<AuditStamp> auditStamp() { … } static void stamp(Auditable x, Actor actor, Instant at) { … } }`. El sellado de Go se conserva porque sólo `Auditable.stamp`, dentro del paquete, puede escribir en `Audited`. Es la única interfaz que expone su componente.
- `record FieldChange(String field, Optional<Object> oldValue, Optional<Object> newValue)` (`new` es palabra reservada), con **`static List<FieldChange> FieldChange.diff(Map<String, ?> before, Map<String, ?> after)`**: mismo recorrido que `audit.go:79-95` (clave de `after` nueva o con valor distinto → cambio; clave sólo en `before` → baja), ordenado por campo con `GoText.compareCodePoints`. Los mapas no pueden ser `null` (se pasa `Map.of()`); un valor `null` dentro se tolera y sale como `Optional.empty()`.
- **Igualdad de valores de instantánea** (ayudante de paquete `equalValue`). **No es un porte literal** de `traits/helpers.go:12-27`, que prueba un método `Equal` por reflexión, luego `==` y, para lo no comparable, el texto de `fmt.Sprint`. Regla Java, en este orden: (1) `null` sólo iguala a `null`; (2) dos `BigDecimal` → `compareTo == 0` (es el `Equal` del decimal de Go: `10.0` y `10.00` no son un cambio); (3) el resto, `Objects.deepEquals` (el `equals` de `Money`, `Percentage`, `ValidPeriod` y `TagSet` es su `Equal` por C9; los arrays se comparan por contenido). Lo que cambia respecto a Go es el último recurso: divergencia 14.

### 5.6 Estructura de `docs/correspondencias.md`

1. **Convenciones** (C1–C15, con §2.1.1 y §2.1.2 enteros, cada una con su porqué).
2. **Correspondencias símbolo a símbolo**, una tabla por paquete: cada tipo, función y método exportado de Go → su equivalente Java o «desaparece (motivo)».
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
| T6 | `vocab` D: `Email`, `URL` | T5, T6a | `fable` / alto | Dos analizadores escritos a mano; el mayor riesgo de divergencia |
| T7 | `domain.traits` | T6 | `sonnet` / medio | Pequeño y con diseño cerrado |
| T8 | Cierre | T7 | `sonnet` / medio | Documentación y comprobación |

### Briefs

**T0 — Esqueleto y `GoText`.**
- Qué: `pom.xml` según §2.3; `src/main/java/io/github/jhermoso/karpo/fw/internal/GoText.java` según §5.1 con `GoTextTest` (la tabla de casos de §5.1, uno a uno); `docs/correspondencias.md` con la estructura de §5.6 y las convenciones C1–C15 escritas; `BACKLOG.md` con: JUnit 6, cancelación en `Context`, medir la traza de `ValidationException`, obligaciones de serialización, `approval`.
- Cómo se comprueba: `.\mvnw.cmd -v` dice Java 25; `.\mvnw.cmd -q verify` sin salida; con `JAVA_HOME` sin poner, el enforcer falla nombrando la versión; PIT sobre `…fw.internal.*` arranca y deja informe en `target/pit-reports/`.
- Si JaCoCo o surefire no funcionan con JDK 25: se para y se informa (sin cobertura no hay «hecho»).
- **Si PIT no arranca, antes de darlo por «no ejecutado» se descarta, en este orden, la configuración propia del pom:** (1) leer el error: si menciona `@{argLine}`, el agente de JaCoCo o una opción de JVM no reconocida, es la herencia de la configuración de surefire; (2) repetir con `-DparseSurefireConfig=false` y, si arranca así, dejar en la configuración de `pitest-maven` del pom `parseSurefireConfig=false` y `jvmArgs` con `-Duser.language=tr` y `-Duser.country=TR`; (3) `-Dthreads=1`; (4) la última `pitest-junit5-plugin` publicada en Maven Central. Sólo si las cuatro fallan, la mutación figura como **«no ejecutada»** en todo el encargo, con el error copiado, y se sigue. No se cambia de herramienta ni se añade ninguna dependencia. Los nombres de las opciones se confirman con la documentación de PIT 1.30.2.
- También anota en correspondencias (dato que no se conoce): si PIT corre con la región turca o con la de la máquina; y si JaCoCo cuenta como líneas los métodos generados de un `record` y el constructor privado de una clase de utilidades (se mira en `target/site/jacoco/` con `GoText`; si los cuenta, las clases de utilidades llevan su constructor privado probado por reflexión o se asume en el margen del 80 %, y se dice).

**T1 — `domain.spec`.** Qué: §5.2 completo y las 4 pruebas de `spec/spec_test.go` (§2.2). Pruebas nuevas para lo que Go no cubre: las 10 operaciones de `CompareField`; `Field.name`/`value`; `OrderedField.lt`; `TimeField.atOrAfter`/`before`/`atOrBefore`/`between`/`desc`; `OptionalField.isNotNull`/`in`; cada `name()`; `Spec.of`; `Exprs.format` de los siete nodos y de cada clase de valor (cadena con comillas, booleano, entero, `BigDecimal`, lista, `Instant`); `Exprs.walk` con corte; `Compare` con valor incoherente con el operador (negativa, en los dos sentidos); `in`/`notIn` vacíos; orden de `TextField` con un carácter suplementario frente a U+FF5E; `Order.of` sin comparador; `none()` e `isEmpty()` de colección. Comprobación: verify; PIT `…domain.spec.*`.

**T2 — `domain`.** Qué: §5.3 completo y las 11 pruebas de `domain_test.go`. Pruebas nuevas:
- `DomainExceptionTest`: lo que pide §2.1.1 (cuatro formas × ocho categorías, subclase de prueba, `switch` exhaustivo, accesores vacíos), más los mensajes con datos con un id que lleva comillas y salto de línea, y `ValidationException(List.of())` → `IllegalArgumentException`.
- `Validation`: `merge` con prefijo vacío; `merge` de una `ValidationException` sin errores de campo (entra como `invalid`); `attempt` válida, inválida, otra `DomainException`, y una `IllegalStateException` que debe salir; `validateAll` con una `ValidationException` de detalle libre (sale tal cual, sin juntar).
- `Context`: derivar no altera el original; clave ausente; dos claves con el mismo nombre; valor redefinido en un hijo.
- `Envelopes`: corte en mitad de un carácter de 2, 3 y 4 bytes; `n` 0; `n` negativo → `IllegalArgumentException`; clave vacía (dos llamadas dan claves distintas con prefijo `no-id:`), de 64 y de 65 bytes, con no ASCII.
- `UUID`: `fromBytes` con 15 y 17 bytes; `bytes()` no expone el array; `parse` con llaves desparejadas, guiones mal puestos y un no hexadecimal; `generate()` desde 8 hilos sin repetidos. `LongID`. Clases base de identificador (mismo valor y distinta clase → distintos).
- `BaseEntity` con id `null` (mensaje `identifier must not be zero`) y con id cero (mensaje con el nombre de la clase); `BaseAggregateRoot` con `kind` vacío e id cero a la vez (gana `kind`); `raise(null)` → NPE.
- `PageRequest.of`, `Page.map`, `UnitOfWork` como lambda, `DomainClock.set` y su `close` (también anidados). Las pruebas que cambian el reloj lo reponen con `try`-con-recursos.

Comprobación: verify; PIT de `…domain.*` excluyendo los tres subpaquetes.

**T3, T4, T5 — `vocab` A, B y C.** Qué: los tipos de su fila según §5.4, con sus pruebas de §2.2, **un caso negativo por cada código de error de cada tipo** (comprobando campo, código y mensaje), y pruebas nuevas para lo que las pruebas de Go no ejecutan:
- T3: todo `LanguageCode`; `Remark.of`; `TagSet.with`/`equals`/`hashCode`; `Actor.toString` (con y sin id); `FactReference.toString`; `RegulationSource.withDescription`; longitudes en el límite exacto con caracteres de varios bytes (nombre de 200 y 201 runas con `ñ`; código de hecho de 50 y 51 bytes).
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

**T6a — Tablas diferenciales.** Qué: en una carpeta temporal **fuera del repositorio**, dos programas de Go que sólo usan la biblioteca estándar (`net/mail`, `net/url`, `strings`, `unicode/utf8`) y reproducen `vocab/email.go:15-47` y `vocab/url.go:11-21` (copiadas, no importadas: no se descarga nada). Para cada entrada imprimen `aceptada` y la forma normalizada. Salida: dos ficheros de datos (una línea por entrada, tres campos, con las entradas escapadas para que quepan en una línea) que T6 copia a `src/test/resources/io/github/jhermoso/karpo/fw/domain/vocab/`, con una cabecera que diga la versión de Go y cómo se generaron (sin rutas del equipo).

Entradas mínimas de **correo** (80 o más). Lo ya observado al ejecutar Go, que la tabla debe confirmar: se aceptan `ñ@x.com`, `a@ñ.com`, `a@x_y.com`, `a@[1.2.3.4]`; se rechazan `a@b` (una sola etiqueta), `a..b@x.com`, `.a@x.com`, `a.@x.com`, `a@x.com.`, `a(c)@x.com`, `a b@x.com`, `"a b"@x.com`, `<a@x.com>`, `Name <a@x.com>`. Además: los seis inválidos de `vocab_test.go:48-61`; cada carácter de `atext` (``!#$%&'*+-/=?^_`{|}~``) en la parte local y en el dominio; literales de dominio con contenido variado (`[::1]`, `[a]`, `[]`, `[1.2.3.4`, `[-a.b]`); etiquetas con guion inicial y final; parte local de 64 y 65 bytes (ASCII y con `ñ`); etiqueta de 63 y 64 bytes; dirección de 254 y 255 runas; mayúsculas (`A@X.COM` → `a@x.com`, `İ@x.com`); espacios y U+00A0 alrededor; dos `@`; sin `@`; sólo `@`; caracteres de control.

Entradas mínimas de **URL** (100 o más). Lo ya observado, a confirmar: `/a b` → `/a%20b`; `/Á` → `/%C3%81`; comillas, `<>`, `|^{}` en la ruta se reescapan; la consulta queda sin tocar (`?q=a b`, `?x=ñ`); host no ASCII admitido; `%zz`, espacio en el host y caracteres de control se rechazan; `http://` y `http:///path` dan host vacío (rechazadas); `HTTPS://Example.com/Path?q=1` → `https://example.com/Path?q=1`. Además: los cuatro inválidos de `vocab_test.go:86-95`; puerto (válido, vacío, no numérico); usuario y contraseña (con y sin caracteres a escapar); IPv6 con y sin zona, con y sin puerto, sin cerrar; `%` válidos e inválidos en host, ruta, consulta y fragmento; fragmento con espacio y no ASCII; `%2F` y `%41` en la ruta (¿se conservan?); host vacío con puerto; `ftp://`, `mailto:`, `//host/ruta`, `/ruta`, `host.com`, cadena vacía; `http:opaco`; espacios y U+00A0 alrededor; `?` y `#` sin nada detrás; ruta con `..` y con doble barra; host con mayúsculas no ASCII (`İ`, `ß`).

Comprobación: los ficheros existen y cada línea tiene sus tres campos.

**T6 — `Email` y `URL`.** Qué: §5.4.1 y §5.4.2; `EmailTest#email`, `URLTest#url` y dos pruebas parametrizadas que recorren las tablas de T6a. Toda fila que Java no reproduzca se arregla o, si reproducirla pide una complejidad desproporcionada, se **quita de la tabla y pasa a una divergencia** numerada en correspondencias con la entrada exacta. Si el porte de `net/url` pasa de unas 500 líneas, para y lo dice antes de seguir. Comprobación: verify; PIT de `…domain.vocab.*` completo, que es el resultado de `vocab` que se anota.

**T7 — `domain.traits`.** Qué: §5.5 y las 5 pruebas de `traits_test.go`. Pruebas nuevas: **una clase de prueba que implementa `Regulated` y `Temporal` a la vez**, respaldada por `Validity`, usada por las dos interfaces; `TestFlag.unmarkAsTest`; `Validity.isValidAt`; `expiresWithin` en sus dos bordes (fin = ahora → falso; fin = ahora + d → cierto); `Audited` sin sellar (todos los `Optional` vacíos); `Auditable.stamp` dos veces; `FieldChange.diff` con un valor `null` (a `null` y a otro valor), con `BigDecimal` de distinta escala (no es cambio), con `Money` `10.0 EUR`/`10.00 EUR` (no es cambio), con arrays de igual contenido (no es cambio), con `1` y `1L` (sí es cambio) y con `List.of(1)` frente a `List.of("1")` (sí es cambio: fija la divergencia 14). Comprobación: verify; PIT `…domain.traits.*`.

**T8 — Cierre.** Qué:
1. Ejecutar PIT de los cinco paquetes sobre el último commit y anotar por paquete mutantes generados, muertos, supervivientes, sin cobertura y con tiempo agotado, y la explicación de cada equivalente.
2. `README.md`: estado («Dominio portado»), cómo se comprueba, cobertura por paquete, estado de la mutación por paquete (con «no ejecutada» si es el caso) y enlace a `docs/correspondencias.md`.
3. Repaso de correspondencias §2 contra la fuente: en `.work/karpo-fw-go/pkg/domain` y en `spec`, `vocab`, `traits`, `grep -n "^func [A-Z]\|^func ([^)]*) [A-Z]\|^type [A-Z]\|^\t[A-Z][A-Za-z]* *=\|^var [A-Z]\|^const [A-Z]"` sobre los `.go` que no son de prueba; cada símbolo exportado tiene fila. Y las 40 pruebas de §2.2 existen con ese nombre (`grep -c '^func Test'` da 11, 4, 5, 19 y 1).
4. Ninguna ruta del equipo ni dato personal en los ficheros cambiados respecto a `main` (búsqueda de `C:\`, `Users` y el nombre de la máquina); ningún enlace relativo roto.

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
Las dos tablas de T6a. Son la única comprobación de fidelidad de correo y URL; lo que no esté en ellas no está garantizado y así se escribe.

---

## 8. Riesgos y lo no comprobado

- Que JaCoCo 0.8.16, PIT 1.30.2 y su adaptador funcionen con bytecode de Java 25 y JUnit 5.14.5: **no comprobado**; lo resuelve T0.
- Cómo trata `pitest-maven` el `argLine` de surefire con `@{argLine}`: **no comprobado**; T0 lo comprueba con la salida escrita en su brief.
- Que un `switch` de patrones sobre una clase abstracta sellada con subclases `non-sealed` sea exhaustivo sin `default`: lo afirmo por la regla del lenguaje, sin haberlo compilado; lo confirma la prueba de T2. Si no compilara, se para y se informa: es la base de C2.
- Tiempo de PIT en `vocab`: desconocido.
- Que `Character.toUpperCase(int)`/`toLowerCase(int)`/`isLetter`/`isDigit` del JDK 25 coincidan con Go en todo Unicode: no comprobado; se prueba la muestra de §5.1 (divergencia 7).
- Los dos redondeos marcados † en la tabla de T4 no se ejecutaron en Go: si T4 dispone de Go, los confirma con un programa desechable fuera del repositorio; si no, lo dice.
- El porte de `net/url` es la pieza más grande y la que más puede crecer.
- Las referencias a la JLS o a *Effective Java* que lleve `docs/correspondencias.md` se escriben sin número de sección si no se tiene el texto delante.

---

## 9. Desviaciones del contrato (se informan a Javier)

Todas por la misma razón admitida: reproducir a Go añadiría complejidad innecesaria. Cada una lleva fila numerada en `docs/correspondencias.md` §3 con su porqué.

| N.º | Desviación | Por qué no se reproduce |
|---|---|---|
| 1 | **Más estricto:** los `record` validan en su constructor (`Identification`, `FactReference`, `RegulationSource`, `ValidPeriod`); `PageRequest` siempre está normalizada; `Regulated` exige origen y periodo; y un `null` donde Go tolera nil (`Raise(nil)`, `Walk(nil)`, `Format(nil)`, especificación nil, `SetClock(nil)`) lanza NPE | Java no tiene literales de struct ni valores cero; tolerar `null` contradice C4 |
| 2 | `errors.Is` a través de `errors.Join` y de envolturas: sin equivalente; las excepciones de dominio no se envuelven | Un ayudante que recorra causas y suprimidas invitaría a envolver |
| 3 | `URL.Parsed()` queda en `scheme()`, `host()` y `toURI()` | Exponer todo `url.URL` es portar su API entera sin usuario |
| 4 | `spec`: `NaN` y cero negativo se comparan como en `Double.equals`/`compare`, no como en Go; `Fields.ordered` sobre `String` ordena por UTF-16 (`Fields.text` sí ordena como Go); `OrderedField` admite cualquier `Comparable` | Reproducirlo pide tratar cada tipo numérico aparte; los almacenes SQL tampoco coinciden entre sí |
| 5 | `Exprs.format` escribe los valores con formato propio, no con `%#v` | Es sintaxis de Go; su uso son trazas y mensajes |
| 6 | Mensajes: `GoText.quote` no escapa los no imprimibles fuera de ASCII como `%q`; donde Go escribe `%T` sale el nombre de clase Java | Tabla de imprimibles de Go; los nombres de tipo difieren por definición |
| 7 | `GoText.equalFold` y el cambio de caja: reproducidos en la muestra probada, no demostrados para todo Unicode | El JDK no expone la tabla de plegado simple |
| 8 | `Date`: años fuera de 0..9999 y medianoches que no existen por cambio de hora no se garantizan iguales | Go mismo no garantiza cuál de las dos horas devuelve |
| 9 | Correo y URL: garantizado lo que está en las tablas diferenciales; lo que T6 saque de ellas, enumerado | §4 D-F |
| 10 | Añadidos sin equivalente en Go: `Validation.attempt`, `UuidIdentifier`/`LongIdentifier`, `EventMeta.forAggregate`, `RegulationSource.withDescription`, el paquete `internal` | Son la forma Java de algo que en Go hace el lenguaje (retorno de error, incrustación, literal de struct) |
| 11 | **Excepción a C3:** `BaseEntity`/`BaseAggregateRoot` no reciben `Class<ID>`; el mensaje de identidad nula toma la clase del id recibido y, si el id es `null`, dice `identifier must not be zero` (Go escribe siempre el tipo, `entity.go:34-35`) | Pedir la clase en cada constructor de entidad y agregado sólo para un mensaje de error es complejidad innecesaria |
| 12 | `Envelopes.clipBytes` con `n < 0` lanza `IllegalArgumentException`; Go entra en pánico por índice fuera de rango (`envelope.go:10-17`) | Mismo significado (error de programación), con la excepción idiomática. Reproducido en lo esencial |
| 13 | `Date.daysUntil` y `ValidPeriod.duration()` devuelven el valor real; Go pasa por `time.Duration`, que satura en unos 292 años (`date.go:103-105` da como mucho 106751 días; `period.go:102-107`) | Reproducir la saturación sería portar un límite de representación de Go; el resultado de Java es el correcto |
| 14 | `equalValue` de `FieldChange.diff`: Go usa el método `Equal` por reflexión, luego `==` y, para lo no comparable, el texto de `fmt.Sprint` (`traits/helpers.go:12-27`); Java usa `compareTo` para `BigDecimal` y `Objects.deepEquals` para el resto. Difiere con valores no comparables de distinto tipo e igual texto (`[]int{1}` y `[]string{"1"}` son iguales en Go; `List.of(1)` y `List.of("1")` no lo son en Java), con colecciones de decimales de distinta escala (`[]Decimal{10.0}` y `[]Decimal{10.00}` son iguales por `fmt.Sprint`; `List.of(10.0)` y `List.of(10.00)` no lo son con `Objects.deepEquals`; comprobado en JDK 25) y con tipos propios que tengan un `Equal` distinto de su `equals` | El último recurso de Go depende del formato de `fmt`; `toString()` de Java no es equivalente. Los tipos del framework cumplen C9, así que el caso normal coincide |
| 15 | `raise` y `newEventMeta` son `protected`; en Go `Raise` y `NewEventMeta` son exportados | Go no tiene `protected` y necesita exportarlos para que un agregado de otro paquete los alcance por incrustación. En v0.3.0 sólo los llaman métodos del propio agregado (`approval/approval.go:186-267`, `pkg/testing/repotest/widget.go:78,143`, `examples/parties/domain/party.go:93-186`); `protected` dice eso mismo. Más estricto |
| 16 | `ValidPeriod` acepta `from` = 0001-01-01T00:00Z; Go lo rechaza con `from/required` porque es el valor cero de `time.Time` (`period.go:31`) | En Java la ausencia es `null` (C4), que sí da `from/required`; ese `Instant` es un valor como otro |
| 17 | Una `ValidationException` sin errores de campo se trata en `Validation.merge` y en `validateAll` como «otro error». Coincide con Go para `fmt.Errorf("%w…", ErrValidation)`; difiere sólo para un `&ValidationError{}` vacío escrito a mano, que Go aplanaría a nada. Además, el constructor con datos rechaza la lista vacía (`IllegalArgumentException`): el equivalente del literal vacío es el constructor sin argumentos. En v0.3.0 el `ValidationError` vacío sólo lo construye un literal en `domain_test.go:198`; ningún código que no sea de prueba lo crea (`grep -rn 'ValidationError{' pkg --include=*.go`, ejecutado al escribir el plan: los otros cuatro usos —`pkg/application/pipeline/pipeline.go:34`, `pkg/application/pipeline/observed_test.go:37`, `approval/approval.go:224`, `errors.go:148`— llevan `Errors`, y `Validation.Err()` devuelve nil si no hay errores) | Java no distingue las dos cosas con una sola clase por categoría, y un `ValidationError` vacío no lo produce ninguna API de Go |

Correspondencias que no cambian el contrato (fila en §2 de correspondencias, no desviación): las cuatro formas de error de §2.1.1; sufijo `Exception`; `spec.New` → `Spec.of`; funciones `And`/`Or` → `Spec.allOf`/`anyOf`; `UnitOfWork.Do` → `run`; `NewUUID` → `UUID.generate`; `Sub`/`Mul`/`Neg`/`Cmp` → `subtract`/`multiply`/`negate`/`compare`; `Percentage.Of` → `applyTo`; `Len` → `size`; `EqualFold` → `equalsIgnoreCase`; `FieldChange.Old`/`New` → `oldValue`/`newValue`; `Time(loc)`/`BaseTime` → `toInstant`; `RuleViolationError.Message` → `message()`; todo lo de §5.7.

---

## 10. Decisiones para Javier

1. **Coordenadas y paquete raíz** (`io.github.jhermoso:karpo-fw-java`, `io.github.jhermoso.karpo.fw`): el plan las usa tal como las propuso el asesor. Son reversibles hasta que se publique un artefacto o Theros genere código contra ellas; conviene confirmarlas antes de fusionar la PR.

Nada más: ninguna dependencia fuera de la lista y ninguna otra decisión irreversible. Las desviaciones de §9 se le informan, no se le preguntan.

## 11. Consultas al asesor

Ninguna.

Hallazgos:
- [auditor-plan] [Nivel 3, licencias: criterio «librerías con su comparación de licencia»] La tabla de §3 da como licencia «—» para «Correo: propio» y «JDK» para «URL: propio», pero §5.4.1, §5.4.2 y el brief de T6 los construyen como un porte traducido del código fuente de la biblioteca estándar de Go (net/mail: consumeAddrSpec y lo que llama; net/url: Parse, getScheme, parseAuthority, parseHost, unescape/shouldEscape/escape, EscapedPath, String; unas 150 y 350 líneas). Ese código es BSD-3-Clause, © The Go Authors: una traducción es obra derivada y la licencia obliga a conservar el aviso de copyright y el texto de la licencia. El repositorio es público y GPL-2.0 (compatible, pero con esa obligación), y §3 afirma además «Ninguna entra en el código del framework». Para aprobar: (a) la fila de §3 dice la licencia del código que se porta; (b) el brief de T6 ordena una cabecera en cada fichero derivado que diga de qué paquete y versión de Go deriva, con la línea de copyright de Go, y añade al repositorio el texto BSD-3-Clause de Go (fichero de avisos de terceros) más una línea en «Licencia» del README; T8 lo comprueba; (c) fila en docs/correspondencias.md; (d) §10 lo comunica a Javier (el repositorio pasa a contener porciones BSD-3-Clause). Alternativa válida: no traducir el código (escribir desde RFC 5322/3986 y contrastar sólo con las tablas de T6a); el plan debe decir cuál de las dos elige.
- [auditor-plan] [Fidelidad: divergencia conocida sin anotar] La regla de GoText.equalFold de §5.1 («iguales, o iguales tras toUpperCase, o iguales tras toLowerCase», salvo U+0130/U+0131) no reproduce strings.EqualFold en las órbitas de plegado con más de un miembro de la misma caja. Ejecutado con go1.27.0: strings.EqualFold("ϴ", "ϑ") da true; con la regla del plan da false (comprobado en Java: toUpperCase U+03F4→U+03F4 y U+03D1→U+0398; toLowerCase U+03F4→U+03B8 y U+03D1→U+03D1). Afecta a TextField.equalFold y a Name.equalsIgnoreCase. Para aprobar: cambiar la regla a comparar toLowerCase(toUpperCase(cp)) de los dos lados (lo que hace el JDK en regionMatches; con ella el caso da true, comprobado), conservando la excepción de U+0130/U+0131, y añadir el par U+03F4/U+03D1 a la tabla obligatoria de GoTextTest; o, si se deja como está, enumerarlo en la divergencia 7 como caso conocido no reproducido, con su porqué.
- [auditor-plan] [Pruebas de Go y divergencias] TestErrors_MatchSentinels (domain_test.go:198) incluye el caso &domain.ValidationError{} → ErrValidation. §5.3 hace que new ValidationException(List.of()) lance IllegalArgumentException, así que ese sub-caso no se puede portar literal y §2.2 no dice nada de él (sólo de errors.Join). Para aprobar: §2.2 dice cómo se porta (new ValidationException(), forma 3) y §9 anota que el constructor con datos rechaza la lista vacía donde Go admite un ValidationError vacío; la divergencia 17 afirma que «no lo produce ninguna API de Go», pero la propia prueba de Go lo construye con un literal: corregir la frase. En la misma línea, el invariante de Compare (valor vacío si y sólo si IS_NULL/IS_NOT_NULL, con IllegalArgumentException) es más estricto que el literal de struct de Go y no está en la lista de la divergencia 1: añadirlo.
- [auditor-plan] [Menores, a corregir de paso; no impedirían aprobar por sí solos] (1) C6 dice NewX → X.of(...), pero los componentes de traits (new Activation(), new Validity(p), new TestFlag(), new Audited()) y las excepciones usan constructores públicos: como C6 fija la convención del resto del framework, debe decir cuándo va constructor (componentes mutables, excepciones) y cuándo fábrica. (2) Validation.throwIfInvalid() no tiene equivalente en Go y falta en la lista de añadidos de la divergencia 10. (3) La referencia errors.go:44 del mensaje de NotFoundException apunta al método Is; el mensaje está en la línea 43.
- [auditor-plan] Lo demás se ha contrastado con la copia fijada (c5a95977) y está conforme; no hace falta tocarlo: los cuatro paquetes y su orden sin ciclos; las 40 pruebas (11+4+5+19+1) con su equivalente y los 9 sub-casos; todos los símbolos exportados de domain, spec, vocab y traits tienen correspondencia; las tablas de operaciones de los 8 campos de spec coinciden con field.go; las referencias de línea comprobadas por muestreo son exactas; los resultados de Go y de BigDecimal citados (time.Parse, EqualFold de İ/ı/K, ToUpper/ToLower, %q, net/mail, net/url, IntPart, redondeos) se han vuelto a ejecutar y coinciden; las versiones de JUnit 5.14.5, JaCoCo 0.8.16, PIT 1.30.2, pitest-junit5-plugin 1.2.3 y de los plugins de Maven existen en Maven Central; ninguna dependencia fuera de la lista; modelos, esfuerzos y briefs razonables.

## Directrices del asesor para la tercera versión del plan «dominio»

**Recomendación general.** El plan está casi aprobado: el auditor da por conforme todo lo demás. Aplica sólo los cambios de abajo, sin reescribir nada más. No cambies la numeración de divergencias ni los totales (17 divergencias, 40 pruebas, 9 sub-casos): cada hallazgo cabe en una fila que ya existe. Las dos suspensiones vinieron de frases que afirman más de lo comprobado («ninguna API lo produce», «ninguna entra en el código»), así que busca y corrige las que queden de ese tipo.

### 1. Licencia del porte de `net/mail` y `net/url` (el hallazgo que bloquea)

**Elige la opción (a): traducir el código de Go con atribución BSD-3-Clause, y escribe en el plan que es la elegida.** Motivos:

- **Seguro:** `vocab.URL` debe reproducir `net/url.Parse` + `String()`, que no es RFC 3986 (reescapado propio de la ruta, consulta sin tocar, reglas de host). Escribirlo «desde el RFC» y ajustarlo hasta pasar la tabla acaba leyendo el código de Go igualmente, sin la atribución.
- **Seguro:** BSD-3-Clause es compatible con GPL-2.0; sólo obliga a conservar el aviso de copyright, las condiciones y la renuncia.
- **Opinión:** la alternativa (RFC 5322/3986 + tablas de T6a) va contra «pesa más la corrección», el criterio de Javier.

Cambios concretos:

1. **§3, filas «Correo» y «URL».** Licencia: «BSD-3-Clause (© The Go Authors): porte traducido de `net/mail` / `net/url` de Go 1.27.0». Sustituye «Ninguna entra en el código del framework» por: «Ninguna **dependencia** entra en el framework. Sí entra código fuente derivado: `Email` y `URL` son traducciones de porciones de la biblioteca estándar de Go (BSD-3-Clause)».
2. **Dato comprobado para el plan.** El Go instalado es `go1.27.0`, igual que el `go 1.27.0` del `go.mod` de la referencia. Su licencia está en `$(go env GOROOT)/LICENSE` y empieza por `Copyright 2009 The Go Authors.`.
3. **Brief de T6:**
   - Cada fichero Java derivado lleva una cabecera con: el paquete y la versión de Go de que deriva (`net/url` de Go 1.27.0), las funciones portadas, la línea `Copyright 2009 The Go Authors.` y la remisión a `THIRD-PARTY-NOTICES.md`.
   - Los ficheros derivados son las clases de análisis, no los `record` de fachada si no contienen código traducido. Que el plan diga qué ficheros son.
   - Fichero nuevo `THIRD-PARTY-NOTICES.md` en la raíz, con el texto íntegro de BSD-3-Clause **copiado del fichero `LICENSE` del Go instalado, no escrito de memoria**, y la lista de ficheros derivados.
   - Una línea en «Licencia» de `README.md` (hoy dice «GPL-2.0, como `karpo-fw-go`. Véase `LICENSE`.»): «Incluye porciones derivadas de la biblioteca estándar de Go, bajo BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md`».
   - Las tablas de T6a son salidas de ejecutar Go, no código derivado: su cabecera sólo dice versión y método, como ya está.
4. **§1.** Añade `THIRD-PARTY-NOTICES.md` a «Ficheros fuera de `src/`».
5. **§5.6 y §9.** Una fila en `docs/correspondencias.md` §2 (vocab: `Email`, `URL` → «porte traducido de net/mail / net/url, BSD-3-Clause»). Amplía la divergencia 10 o D-F con la procedencia. No hace falta divergencia nueva: no es divergencia de contrato.
6. **T8, punto nuevo.** Comprobar que todo fichero con la marca «The Go Authors» figura en `THIRD-PARTY-NOTICES.md` y a la inversa (`grep -rl "The Go Authors" src`), y que el README lo menciona.
7. **§10, decisión 2 para Javier.** «El repositorio público pasa a contener porciones BSD-3-Clause © The Go Authors (los analizadores de correo y URL), con su aviso. Alternativa si no lo quiere: escribirlos desde los RFC y contrastarlos sólo con las tablas, con menos garantía de fidelidad; afectaría sólo a T6.» T6 es de las últimas tareas, así que su respuesta no bloquea T0–T5.
8. **Alcance del aviso, una frase en §3.** El resto de portes (`checksums`, `phone`, UUID, `capitalizeWords`) derivan de `karpo-fw-go`, GPL-2.0 del mismo titular, y no necesitan aviso de terceros. `GoText` implementa comportamiento observado (lista de espacios, `%q`), no traduce código de Go. Si el constructor acabara traduciendo `strconv.Quote` o `strings.EqualFold`, entraría en el mismo régimen.

### 2. `GoText.equalFold`

**Cambia la regla; no la dejes como divergencia.** El arreglo es de una línea y pesa la corrección.

- **Regla nueva en §5.1:** dos puntos de código son iguales si coinciden, o si `Character.toLowerCase(Character.toUpperCase(a)) == Character.toLowerCase(Character.toUpperCase(b))`. Excepción: U+0130 y U+0131 sólo se igualan a sí mismos (sin ella, `İ`/`i` e `ı`/`I` darían cierto y Go da falso).
- **Filas nuevas en la tabla de `GoTextTest`:**
  - `equalFold("ϴ" U+03F4, "ϑ" U+03D1)` → cierto. El auditor lo ejecutó en Go 1.27.0.
  - Más órbitas de más de dos miembros: `ſ` U+017F / `s`; `µ` U+00B5 / `μ` U+03BC; `ς` U+03C2 / `σ`; `ẞ` U+1E9E / `ß`; `Dž` U+01C5 / `dž` U+01C6. **Opinión razonada:** espero cierto en todas por las tablas de Unicode, pero no las he ejecutado en Go. El plan debe marcarlas † («T0 las confirma con un programa de Go desechable fuera del repositorio antes de fijarlas»), como hace con los redondeos.
- **Divergencia 7.** Mantenla («no demostrado para todo Unicode») y añade que la regla es la de `String.regionMatches(ignoreCase)` del JDK más la excepción turca.
- **`containsFold` no cambia.** Go usa `strings.ToLower` en los dos lados (`spec/field.go:204-206`), no `EqualFold`.
- **Afectados, a nombrar en el plan:** `TextField.equalFold` (`spec/field.go:200`) y `Name.equalsIgnoreCase` (`vocab/name.go:48`).

### 3. `&domain.ValidationError{}` y el invariante de `Compare`

- **§2.2, fila `TestErrors_MatchSentinels`.** Añade a la tercera columna: «el caso `&domain.ValidationError{}` (l. 198) se porta con `new ValidationException()` (forma 3): coincide con la categoría y `errors()` está vacía». Tiene equivalente, así que el total de sub-casos sin equivalente sigue en 9. Dilo explícitamente.
- **§9, divergencia 17.** Sustituye «no lo produce ninguna API de Go» por lo comprobado: «en v0.3.0 sólo lo construye un literal en `domain_test.go:198`; ningún código que no sea de prueba lo crea (`grep 'ValidationError{'` en `pkg/`: los otros usos llevan `Errors` y `Validation.Err()` devuelve nil sin errores)». Añade a la misma fila: «el constructor con datos rechaza la lista vacía (`IllegalArgumentException`); el equivalente del literal vacío es el constructor sin argumentos».
- **§9, divergencia 1.** Añade a la lista de «más estricto»: «`Compare` exige valor vacío si y sólo si el operador es `IS_NULL`/`IS_NOT_NULL` (`IllegalArgumentException`); el literal de struct de Go admite cualquier combinación».
- **Repasa §5 entera** en busca de otros invariantes de constructor más estrictos que el literal de Go y no listados en la 1. Candidatos: `AnyExpr`/`NotExpr` con `null`, las listas copiadas con `List.copyOf` (rechaza elementos `null`), `EventMeta`, `AuditStamp`, `FieldChange`. Basta una frase general en la 1: «todo `record` rechaza componentes `null` y los literales de struct de Go no; casos con regla propia: …».

### 4. Menores

1. **C6, texto propuesto:** «`NewX`/`MustX` de un **valor** (inmutable, validado) → fábrica estática `X.of(...)`; `ParseX` → `X.parse`. Van con **constructor público**: (a) las excepciones, por idioma de Java y para poder subclasificarlas; (b) los componentes mutables con estado (`Activation`, `Validity`, `TestFlag`, `Audited`, `Validation`), cuyo `new` sin validación equivale al valor cero útil de Go; la reconstrucción desde persistencia es `X.restored(...)`. Las clases base abstractas, con constructor protegido.» Comprueba que §5 no lo contradiga: `Validation` hoy no dice cómo se crea; debe decir `new Validation()`.
2. **Divergencia 10.** Añade `Validation.throwIfInvalid()`. Repasa la lista contra §5 por si falta otro añadido sin equivalente. Candidatos: `Date.today(ZoneId)`, `PageRequest.of`, `Fields`, `Exprs`, `Envelopes`, `Vocab`, `DocumentRules`, `Activation.restored`/`TestFlag.restored`/`Audited.restored`, `Spec.from`. Para cada uno, o lo marcas como añadido o dices a qué símbolo de Go corresponde.
3. **Referencia de línea.** El mensaje de `NotFoundException` está en `errors.go:43` (la 44 es `Is`). He comprobado las vecinas: `Conflict.Error` 59-61, `ValidationError.Error` 76-82, `RuleViolationError.Error` 96, `Validation.Merge` 123, `Err` 144-148. El plan cita `errors.go:60` (correcto, es el `Sprintf`), `76-82`, `96` y `130-132`: quedan bien.

### 5. Para no suspender por cuarta vez

- Actualiza el párrafo «Qué cambia respecto a la versión anterior» con estos cuatro bloques. Mantén «No se ha ejecutado ninguna construcción de Maven».
- Tras editar, comprueba la coherencia de cifras y referencias cruzadas: 17 divergencias en §5.6, §9 y T8; 40 pruebas y 9 sub-casos; la lista de ficheros de §1; `BACKLOG.md` de T0 (sin cambios).
- No toques lo que el auditor declaró conforme (tablas de `spec`, pruebas, versiones, modelos).
- Toda afirmación universal nueva lleva la orden con que se comprobó o la marca «no comprobado; lo confirma Tn».

**Seguro frente a opinión.** Seguro: las líneas de `errors.go` y `domain_test.go:198`, la versión de Go y la ubicación de su `LICENSE`, el `grep` de `ValidationError{`, y los usos de `EqualFold`/`ToLower` en `field.go` y `name.go`; todo leído en la copia fijada y en el equipo en esta consulta. Opinión: la elección de la opción (a), el nombre `THIRD-PARTY-NOTICES.md`, la redacción de C6 y los pares extra de `equalFold` marcados †.

## constructor

- En el paso 4 de T8 (ninguna ruta del equipo en los ficheros cambiados respecto a main) la búsqueda da positivo en ficheros que no son míos y que no debo tocar: docs/trabajo/dominio/consultas.md línea 9 contiene la ruta local completa del repositorio (commit 59dbb14, «Memoria del dominio»); las otras coincidencias (02-plan.md:634, 02-plan-parado.md:612, consultas.md:735) son sólo el patrón de búsqueda «C:\» citado. El repo es público: ¿se corrige esa línea de consultas.md antes del PR, y quién lo hace?
- No había herramienta de subagentes en esta sesión, así que todas las tareas T0–T8 se construyeron en una sola sesión y no se aplicaron los modelos por tarea del plan. ¿Se acepta como desviación o hay que repetir algo?
- La divergencia 18 es nueva (RegionCode.country() devuelve un CountryCode validado: para «ES -MD» Go da «ES » y Java «ES»). ¿Se acepta, o se prefiere que RegionCode rechace esa entrada o que country() devuelva el texto crudo?
- Quedan 13 mutantes equivalentes en el código traducido de Go (GoUrl, GoNetip, MailAddrSpec), explicados uno a uno en la entrega. Matarlos pide apartarse de la traducción literal. ¿Se dejan así o se prefiere reescribir esas líneas?

# Respuestas del asesor — tarea «dominio», consultas del constructor (cierre T8)

Comprobado en la rama `carril/dominio` (HEAD `69f4c46`), en `docs/FORMA-DE-TRABAJO.md` §3 y §5, en `docs/trabajo/dominio/02-plan.md` (reparto, líneas 541-558), en `docs/correspondencias.md` (fila 18), en `RegionCode.java`, en `RegulationTest.java` y en `.work/karpo-fw-go/pkg/domain/vocab/regulation.go` y `country.go`. No he ejecutado Maven ni PIT.

---

## 1. La ruta local en `docs/trabajo/dominio/consultas.md`, línea 9

**Recomendación:** sí se corrige antes de la PR, y lo hace **la sesión que lanza**, no el constructor. Va en un commit aparte que sustituye la ruta por «de este repositorio». No hace falta reescribir la historia.

**Hechos:**
- Es la única coincidencia real en el árbol, fuera de `.work/`. Las otras tres (`02-plan.md:634`, `02-plan-parado.md:612`, `consultas.md:735`) son el patrón de búsqueda citado y se dan por falsos positivos.
- La ruta la escribió una respuesta anterior del asesor. No contiene nombre de usuario ni dato personal, sólo el nombre de una carpeta.
- `consultas.md` es memoria de la tarea, que escribe el arnés. La nota (f) sólo veda al constructor `02-plan.md` y `PULSO.md`, pero la memoria no es entrega suya.
- El commit `59dbb14` sólo está en `carril/dominio`, que no está en `origin` (allí sólo hay `main` y `carril/arnes`). Nada se ha publicado todavía.
- La nota (e) habla de los ficheros. Con el commit de corrección, la punta de la rama cumple.

**Opinión:**
- Tras empujar, la ruta seguirá visible en el commit `59dbb14` de la historia de la rama. Por su contenido no merece reescribir 15 commits.
- Si Javier quiere que no quede rastro, la única forma es reescribir antes del primer empuje. Es decisión suya, y cambiaría los hashes de la rama.
- Para que el paso 4 de T8 no vuelva a dar falsos positivos, el patrón puede exigir letra de unidad y un segmento detrás (`[A-Za-z]:\\[A-Za-z]`).

---

## 2. T0–T8 en una sola sesión, sin los modelos por tarea

**Recomendación:** se acepta como desviación de proceso. No hay que repetir nada por ese motivo; se informa a Javier.

**Hechos:**
- `FORMA-DE-TRABAJO.md` §3 pide que el constructor delegue en subagentes con el modelo del plan. Sin esa herramienta no se podía cumplir.
- Los criterios del auditor de construcción (§5) son todos de resultado: `verify`, 80 % de JaCoCo por paquete, PIT paquete a paquete, fidelidad y las 40 pruebas. Ninguno mira quién escribió cada tarea.
- La historia conserva un commit por tarea (T4 a T8 visibles en `git log`) y las tareas iban en serie de todos modos (plan, línea 541).

**Qué debe decir la entrega:**
- El modelo y el esfuerzo con los que corrió de verdad la sesión única.
- Si fue inferior a `fable` en T0, T4 o T6, que lo diga expresamente. El plan pedía `fable` justo ahí: cadena de herramientas y `GoText`, corrección numérica y de fechas, y los analizadores traducidos.

**Opinión:** en ese caso el auditor concentra su revisión en `Decimals`, `Money`, `Date`, `Email` y `URL`. Las tablas diferenciales con Go y PIT ya cubren ese riesgo, así que basta con revisar, no con rehacer. Lo que se pierde de verdad es el contexto independiente por tarea, y eso lo compensa el auditor, que sí parte de cero.

---

## 3. Divergencia 18: `RegionCode.country()`

**Recomendación:** se acepta la opción actual (`country()` devuelve un `CountryCode` validado), con dos correcciones pequeñas antes de entregar: ampliar la fila 18 y añadir la prueba que falta. Además se informa a Javier de que es un defecto de Go.

**Por qué no las alternativas:**
- **Devolver el texto crudo** obligaría a tener un `CountryCode` sin validar o a cambiar el tipo de retorno. Las dos cosas rompen C4/C6 y cambian la operación.
- **Rechazar la entrada** hace a Java más estricto que Go en el constructor. Es la solución limpia, pero cambia el conjunto de entradas aceptadas del contrato, y eso le toca a Go primero.

**Hechos:**
- `NewRegionCode` valida el país con `NewCountryCode`, que recorta espacios (`country.go:29`), pero guarda el código sin recortar (`regulation.go:14-22`).
- `Country()` construye después `CountryCode{"ES "}` saltándose el constructor (`regulation.go:35-38`). Ese valor no puede existir por ninguna otra vía y no iguala a ningún país.
- La divergencia no se queda en `country()`. Para `"ES -MD"`:
  - `NewRegulationSource` con países `[ES]`: Go lo rechaza con `regions/scope`; Java lo acepta.
  - `AppliesInRegion` sin regiones listadas: Go da falso para España; Java da verdadero.
- La fila 18 sólo menciona `country()`. Faltan esas dos consecuencias.
- **Ninguna prueba fija hoy este caso.** `RegulationTest` no contiene ninguna entrada con espacio antes del guion. §5 pide una prueba por cada cambio de comportamiento.

**Prueba que falta:** `RegionCode.of("ES -MD")` conserva el valor `"ES -MD"`, `country()` es `SPAIN`, y los dos efectos derivados en `RegulationSource`.

**Opinión:**
- El comportamiento de Java es el que la documentación del tipo en Go dice querer: «la parte del país debe ser un CountryCode válido».
- Conviene apuntar en `BACKLOG.md` «proponer en karpo-fw-go que `NewRegionCode` rechace el espacio antes del guion; cuando Go lo cambie, Java le sigue y la fila 18 desaparece».
- Queda una rareza común a las dos implementaciones: `"ES -MD"` y `"ES-MD"` son regiones distintas para `equals`.

---

## 4. Los 13 mutantes equivalentes en `GoUrl`, `GoNetip` y `MailAddrSpec`

**Recomendación:** se dejan así. No se reescriben esas líneas.

**Hechos:**
- §5 de `FORMA-DE-TRABAJO.md`: un mutante equivalente cuenta como explicado si la entrega dice por qué lo es. Sólo impide aprobar un superviviente sin explicar.
- Un mutante equivalente no se puede matar con pruebas. La única forma de quitarlo es reestructurar el código.

**Opinión:**
- Reestructurar el código traducido es el peor intercambio posible aquí. No da ninguna ganancia observable.
- Se perdería la correspondencia línea a línea con `net/url`, `net/netip` y `net/mail`, que es lo que permite auditar contra el original, sostiene el aviso BSD-3-Clause y facilita resincronizar con futuras versiones de Go.
- Se añadiría riesgo de divergencia justo donde el plan sitúa el mayor (T6). El cuestionario pone la corrección por delante.

**Condiciones:**
- Cada uno de los 13 lleva en la entrega fichero, línea, mutador y la razón concreta por la que ninguna entrada lo distingue. No he visto la lista, así que no la doy por verificada: eso le toca al auditor.
- Si alguno resulta distinguible por alguna entrada, se arregla con una prueba (mejor una fila más en la tabla diferencial con Go), no reescribiendo.
- La lista queda en un sitio durable (`BACKLOG.md` o la sección de PIT de `docs/correspondencias.md`), no sólo en la respuesta del constructor. Así la próxima pasada de PIT no los vuelve a investigar.

---

## Para el informe a Javier

- La desviación de proceso del punto 2.
- La divergencia 18 con su alcance completo, y la propuesta de corregir `NewRegionCode` en Go.
- Los 13 mutantes equivalentes, aceptados.
- La corrección de la ruta en `consultas.md`, y que seguirá visible en la historia de la rama salvo que él prefiera reescribirla antes del primer empuje.

## orquestador (por constructor)

El auditor ha suspendido 2 veces esta entrega del constructor. Da directrices concretas para que apruebe a la siguiente.

Entrega:
# Entrega del constructor — tarea «dominio» (vuelta 2, hallazgos del auditor)

Los cuatro hallazgos están resueltos y `carril/dominio` queda en `4ff91bd`, con el árbol limpio. `.\mvnw.cmd -q verify` termina con código 0 y sin salida sobre ese commit, con JDK 25.0.5.1 y Maven 3.9.16.

Hay dos commits nuevos sobre `341d16a`:

- `37cb5fd` quita la ruta local de la memoria de la tarea.
- `4ff91bd` corrige `UUID.parse` y `URL.of`, con sus pruebas, la documentación y las cifras.

## Hallazgo 1 — `URL.of` dejaba escapar `NoSuchElementException`

- **Decisión: se rechaza con `ValidationException` `url/format`.** Una `URL` de Java siempre tiene `scheme()` y `host()`; aceptarla como Go obligaría a inventar el host de una URL que no se puede volver a leer.
- **Código (`URL.java`).** Los dos análisis lanzan ahora el mismo error del dominio, así que `URL.of` no deja salir ninguna excepción del JDK aunque la forma escrita no se vuelva a analizar. El mensaje cita la entrada recortada.
- **Prueba: `URLTest#ipv6ZoneThatCannotBeReadBackIsRejected`.** Fija las tres entradas del auditor, el texto del mensaje y que la zona ASCII (`%25en0`) se sigue aceptando como en Go.
- **Go 1.27.0 contra la copia fijada.** `NewURL` acepta las tres y `Parsed()` es nil; para `http://[fe80::1%25ñ]/` devuelve `http://[fe80::1%25%C3%B1]/`. Ojo: `NewURL` no hace un segundo análisis; es `Parsed()` quien descarta el error (`url.go:39-41`).
- **Documentación.** Fila 19 nueva en `docs/correspondencias.md` §3 y propuesta a `karpo-fw-go` en `BACKLOG.md`.
- **Tablas.** `url-go.tsv` no lleva fila con zona no ASCII porque el resultado diverge. `url-raw-go.tsv` ya tenía las dos filas que prueban que `GoUrl` hace lo mismo que `net/url` (líneas 67 y 68).

## Hallazgo 2 — `UUID.parse` citaba otra cadena que Go

- **Decisión: se corrige el código**, no la fila.
- **Código (`UUID.java`).** Mide y quita los guiones en bytes de UTF-8 y sólo después mira si son hexadecimales, como `ParseUUID`.
- **Prueba.** Seis filas nuevas en `UUIDTest#parseRejectsMalformedInputQuotingWhatGoQuotes`. Los seis mensajes esperados son la salida de Go 1.27.0:

  | Entrada | Lo que cita Go (y ahora Java) |
  |---|---|
  | `018f4e2a-7b3c-7d1e-8f90-12345689ébc` (el caso del auditor) | `018f4e2a7b3c7d1e8f9012345689ébc` |
  | `018fé2a-7b3c-7d1e-8f90-123456789abc` | `018fé2a7b3c7d1e8f90123456789abc` |
  | `{018fé2a-7b3c-7d1e-8f90-123456789abc}` | `018fé2a7b3c7d1e8f90123456789abc` |
  | `018f4é2a-7b3c-7d1e-8f90-123456789bc` (el byte 8 no es guion) | la entrada tal cual |
  | `018f4e2a-7b3c-7d1e-8f90-123456789abé` (37 bytes) | la entrada tal cual |
  | `018f4e2a7b3c7d1e8f90123456789aé` (32 bytes) | la entrada tal cual |

- **Fila 6 de `docs/correspondencias.md`.** Ya no dice que Java rechaza de entrada lo no ASCII; dice que corta en bytes como Go y que el texto sólo puede diferir por `%q`.
- **Sin cubrir.** Un `String` de Java con un sustituto suelto (UTF-16 mal formado) no tiene equivalente en Go; no lo he probado ni anotado.

## Hallazgo 3 — ruta local en `consultas.md`

- La línea 9 de `docs/trabajo/dominio/consultas.md` dice ahora «de este repositorio».
- La búsqueda de `C:\`, `Paranoia` y `Users\` en los ficheros versionados sólo encuentra ya las tres líneas que describen esa misma búsqueda (`02-plan.md`, `02-plan-parado.md`, `consultas.md:735`).
- La ruta sigue en la historia de la rama (`59dbb14`). La rama no está empujada: si Javier quiere que no llegue a GitHub, hay que reescribir la historia antes de empujar. Eso le toca a la sesión que lanza.

## Hallazgo 4 — los cinco `TIMED_OUT`

- Repetí la pasada de PIT de `domain.vocab` con `-DtimeoutFactor=4 -Dthreads=1`. Los cinco siguen sin acabar: `Money.java:114`, `:119` y `:123`, y `Vocab.java:64` y `:66`.
- Queda dicho en `docs/correspondencias.md` §4.3 y en el README.

## Comandos y resultados

- `.\mvnw.cmd -v`: Java version 25.0.5.1, Maven 3.9.16.
- `.\mvnw.cmd -q verify` sobre `4ff91bd`: código 0, sin salida.
- PIT de `domain` (con `excludedClasses` para sus tres subpaquetes) y de `domain.vocab`: código 0 los dos.

| Paquete | Líneas (JaCoCo) | Ramas | Mutantes | Muertos | Supervivientes | Sin cobertura | Tiempo agotado |
|---|---|---|---|---|---|---|---|
| `internal` | 103 de 103 | 85 de 85 | 92 | 92 | 0 | 0 | 0 |
| `domain` | 306 de 308 | 106 de 106 | 165 | 165 | 0 | 0 | 0 |
| `domain.spec` | 329 de 329 | 148 de 149 | 262 | 262 | 0 | 0 | 0 |
| `domain.vocab` | 1.231 de 1.235 | 1.102 de 1.128 | 1.125 | 1.110 | 9 | 1 | 5 |
| `domain.traits` | 91 de 91 | 26 de 26 | 53 | 53 | 0 | 0 | 0 |

- Las cifras de JaCoCo de `domain` y `domain.vocab` son del `verify` anterior a los dos commits; después sólo cambiaron el README y `docs/correspondencias.md`. Las de PIT de esos dos paquetes son de esta vuelta.
- Las cifras de `internal`, `domain.spec` y `domain.traits` son las del cierre anterior, que el auditor reprodujo; su código no ha cambiado.
- Los 9 supervivientes y el mutante sin cobertura de `domain.vocab` son los mismos diez equivalentes de §4.3, en las mismas líneas. El cambio de `URL.java` no añade ninguno.

## No ejecutado

- PIT de `internal`, `domain.spec` y `domain.traits` en esta vuelta.
- La tabla diferencial completa Go↔Java no se ha regenerado: sólo ejecuté en Go los seis UUID y las cuatro URL de arriba, con un programa desechable fuera del repositorio.

## Desviaciones

- **Del contrato de Go.** Divergencia 19 nueva: Java rechaza una entrada que Go acepta. El único caso conocido es la zona IPv6 no ASCII.
- **De proceso.** Como en la vuelta anterior: una sola sesión (Fable 5.2), sin subagentes por tarea.

## Pendiente para la sesión que lanza

- Informar a Javier de la divergencia 19 y de su propuesta para `karpo-fw-go`, junto con la 18.
- Decidir si se reescribe la historia por la ruta de `59dbb14`.
- No he empujado ni abierto la PR.

## Ficheros

- `src/main/java/io/github/jhermoso/karpo/fw/domain/UUID.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/URL.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/UUIDTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/URLTest.java`
- `docs/correspondencias.md` (filas 6 y 19, §4.3)
- `docs/trabajo/dominio/consultas.md` (línea 9)
- `README.md`
- `BACKLOG.md`

Hallazgos:
- [auditor-construccion] Los cuatro hallazgos de la vuelta anterior están bien resueltos; lo que impide aprobar es un único fallo nuevo, del mismo tipo que el de `URL.of` de la vuelta 1 (entrada exótica mal tratada por un validador) y que el propio constructor deja apuntado como «sin cubrir» para UUID: el texto UTF-16 mal formado (un sustituto suelto, U+D800–U+DFFF sin pareja) no se rechaza ni está probado ni anotado. Incumple «cada cambio de comportamiento tiene su prueba, también el caso negativo», «fidelidad» (divergencia sin fila en `docs/correspondencias.md`) y «la revisión de corrección no deja hallazgos abiertos». Ejecutado contra `target/classes` de `4ff91bd` y contra Go 1.27.0 con la copia fijada: (a) `Email.of("a\uD800@x.com")` y `Email.of("a@x\uDC00.com")` se ACEPTAN y el valor guarda el sustituto suelto. `MailAddrSpec.java:184` (`isMultibyte`: `r >= 0x80`) da por bueno cualquier `char`, y la traducción de `consumeAtom` (`MailAddrSpec.java:86`) omitió la comprobación de codificación que sí hace Go (`net/mail` `message.go:700`, «invalid utf-8 in address»); la cabecera del fichero no la lista entre lo no portado. Go rechaza el caso análogo: `NewEmail("a\xed\xa0\x80@x.com")` da `email/format`. Un `Email` así no se puede escribir en UTF-8 sin convertirse en otra dirección (`a?@x.com`). (b) `URL.of` convierte el sustituto suelto en `?`, que es el delimitador de consulta: `Vocab.java:39` usa `getBytes(UTF_8)`, que lo sustituye por 0x3F, y `GoUrl.java:236` analiza ya esa cadena. `URL.of("http://x.com/a\uD800b")` devuelve `http://x.com/a?b`, y `URL.of("http://good.com\uD800.evil.com/")` devuelve `http://good.com?.evil.com/` con `host()` = `good.com`. Go, con los bytes mal formados análogos, conserva la estructura (`http://x.com/a%ED%A0%80b`; el host sigue incluyendo `.evil.com`). (c) `UUID.parse` (`UUID.java:84`) sí rechaza siempre, pero por el camino de 36 bytes el mensaje cita `?` en vez del carácter recibido; sin prueba.
- [auditor-construccion] Qué hace falta para aprobar: (1) `Email.of` rechaza con `email/format` toda cadena con un sustituto suelto (parte local y dominio), con su prueba negativa; (2) `URL.of` deja de convertirlo en `?`: lo coherente con la divergencia 19 es rechazarlo con `url/format` (no se puede escribir y volver a leer), con prueba que incluya `http://good.com\uD800.evil.com/` y un caso en ruta, consulta y usuario; (3) una prueba de `UUID.parse` con sustituto suelto (36 y 32 bytes) que fije el rechazo y el texto citado; (4) una fila en `docs/correspondencias.md` §3 que diga qué hace el dominio con UTF-16 mal formado, que no tiene equivalente exacto en Go: rechazado en `Email`, `URL` y `UUID`; pasa tal cual en texto libre (`Name`, `Description`…), igual que Go deja pasar bytes que no son UTF-8 (`NewName("Ana\xed\xa0\x80")` se acepta); y `Envelopes.envelopeKey` (`Envelopes.java:54`), cuya huella trata todos los sustitutos sueltos como `?`. Si alguno de los dos primeros se quisiera dejar como está en vez de corregirlo, tiene que ir como divergencia justificada por complejidad innecesaria e informada a Javier; rechazar un sustituto suelto son pocas líneas, así que no veo esa justificación. (5) Repetir `verify` y PIT de `domain` y `domain.vocab` y actualizar las cifras del README y de §4.3.
- [auditor-construccion] Para el registro, comprobado por mí en esta vuelta y conforme (no impide aprobar): `.\mvnw.cmd -q verify` con JDK 25.0.5.1 y Maven 3.9.16 sobre `4ff91bd`: código 0, sin salida, árbol limpio. JaCoCo: `internal` 103/103, `domain` 306/308, `domain.spec` 329/329, `domain.vocab` 1.231/1.235, `domain.traits` 91/91 (coincide con el README). PIT de `domain.vocab`: 1.125 mutantes, 1.110 muertos, 9 supervivientes, 1 sin cobertura, 5 por tiempo agotado, en las mismas líneas que §4.3 (`GoUrl` 291/361/371/379, `GoNetip` 69/132, `MailAddrSpec` 40/57/191/193; `Money` 114/119/123 y `Vocab` 64/66). PIT de `domain`: 165 de 165 muertos; en mi primera pasada un mutante (`ValidationException.java:51`) salió `RUN_ERROR` por un corte del socket del proceso hijo de PIT («Connection reset», 0 pruebas ejecutadas), y al repetir la pasada murió: fue un fallo de infraestructura, no del código. Diferencial Go↔Java con 48.863 entradas de `UUID.parse` (con no ASCII insertado, sustituido y con llaves): mismo resultado en todas; 3.640 mensajes difieren sólo en lo que dice la divergencia 6 (`%q` escapa U+0085, U+00A0, U+200B y U+FEFF). Con 1.628 URL: 1.188 iguales y 440 distintas, todas con zona IPv6 no ASCII (divergencia 19: Go acepta con `Parsed()` nil, Java `url/format`); ninguna excepción del JDK. Las seis citas de UUID y las cuatro URL de la entrega coinciden con Go 1.27.0. 6,8 millones de llamadas con cadenas adversas a las 17 fábricas de texto del dominio: sólo salen excepciones del dominio. Las 40 pruebas de Go figuran en `docs/correspondencias.md` §4.1; única dependencia, JUnit en pruebas; `src/main` sólo importa el JDK; ningún enlace relativo roto; ninguna ruta local en los ficheros versionados (sólo las tres líneas que describen la búsqueda); los dos commits van en español y con la línea de coautoría. No ejecutado por mí: PIT de `internal`, `domain.spec` y `domain.traits` (su código no cambia desde `341d16a`; di por buenas las salidas de las 15:49–15:52, posteriores a ese commit: 92/92, 262/262 y 53/53 muertos) y la repetición de `domain.vocab` con `-DtimeoutFactor=4 -Dthreads=1` (mi pasada, con los valores por defecto, da los mismos cinco `TIMED_OUT`, y el informe del constructor también).

# Asesor — directrices para la vuelta 3 de «dominio»

**Recomendación:** haz exactamente los cinco puntos del auditor, pero trata el hallazgo como una clase entera (UTF-16 mal formado en todo el dominio), no como tres casos. Las dos suspensiones han sido del mismo tipo: una entrada exótica que un validador trata mal, y que el auditor encuentra con un barrido diferencial. Aprobarás si tu propio barrido llega antes que el suyo y cada resultado queda corregido o fijado con prueba y fila.

He leído el código de `4ff91bd`; no he ejecutado nada. Lo que afirmo sobre Go 1.27 (`net/mail`, `NewName`) lo tomo del informe del auditor.

## 1. Un solo ayudante, en `internal/GoText`

- Añade `GoText.isWellFormed(String)`: verdadero si la cadena no tiene ningún sustituto suelto.
- Forma que recomiendo (opinión): `s.codePoints().noneMatch(cp -> Character.getType(cp) == Character.SURROGATE)`.
  - `String.codePoints()` entrega cada sustituto suelto como su propio valor y cada par bien formado como un punto suplementario (Javadoc de `CharSequence.codePoints`).
  - No lleva comparaciones de rango, así que PIT no genera mutantes de frontera equivalentes.
- Pruebas en `GoTextTest`:
  - Rechaza: alto suelto al final, alto seguido de algo que no es bajo, bajo suelto al principio, par invertido (`\uDC00\uD800`).
  - Acepta: cadena vacía, ASCII, U+D7FF, U+E000 y un par válido (U+1F600).
- No uses `getBytes` ni `CharsetEncoder` para detectarlo: `getBytes(UTF_8)` sustituye en silencio por `?`, y ese es el origen del fallo.

## 2. `Email` (punto 1 del auditor)

- Pon la comprobación en `MailAddrSpec.parseAddress`, al principio: si la cadena no está bien formada, `Optional.empty()`. `Email` ya lo convierte en `email/format`.
- Es el equivalente de la comprobación «invalid utf-8 in address» de `consumeAtom` en Go. Dilo en un comentario y corrige la cabecera del fichero, que hoy no dice que esa comprobación falte ni que esté adaptada.
- No toques `isMultibyte` (`MailAddrSpec.java:184`). Con la comprobación previa ya sólo ve caracteres bien formados, y cambiarlo crearía mutantes nuevos.
- Pruebas en `EmailTest`:
  - Negativas: `a\uD800@x.com`, `a@x\uDC00.com`, alto suelto justo antes de `@`, bajo suelto al principio. Código `email/format` y texto del mensaje.
  - Positiva: una dirección con un par válido, con el resultado que dé Go 1.27 para esa misma entrada. Sin ella, el mutante «rechaza todo sustituto» sobrevive.

## 3. `URL` (punto 2 del auditor)

- En `URL.of`, tras `trimSpace` y antes de `GoUrl.parse`: `if (!GoText.isWellFormed(t)) throw rejected(t);`.
- Es coherente con la divergencia 19: lo que no se puede escribir y volver a leer no es una URL.
- Pruebas en `URLTest`, todas con `url/format` y el texto del mensaje:
  - `http://good.com\uD800.evil.com/` (host).
  - Un caso en ruta, otro en consulta, otro en usuario (`http://u\uD800@x.com/`) y otro en fragmento.
  - Positiva: par válido en la ruta, que se acepta y sale escapado como en Go.
- Deja escrito en el Javadoc de `Vocab.bytes` (`Vocab.java:36`) que un sustituto suelto sale como `?` y que quien llama debe haberlo rechazado antes o aceptar sólo ASCII.
- Los otros llamadores de `Vocab.bytes` son `IBAN.java:14`, `CheckDigits.java:67` y `DocumentRules.java:39`. Sólo dan por bueno letras y dígitos ASCII, así que `?` nunca valida. No hace falta cambiarlos, pero sí una prueba negativa en cada uno:
  - `IBAN.of`.
  - `Identification.of`, con la regla genérica y con una española.
  - `CheckDigits.validate`.
- Comprueba que sus mensajes citan la entrada recibida y no la vista por bytes con `?`.

## 4. `UUID.parse` (punto 3 del auditor)

- Tras quitar las llaves y antes de `getBytes` (`UUID.java:84`): `if (!GoText.isWellFormed(t)) throw malformed(t);`.
- Así el mensaje cita lo recibido sin llaves, con el carácter tal cual y nunca `?`. Es una decisión nuestra, porque Go no tiene equivalente exacto; va en la fila nueva.
- Pruebas con el mensaje exacto (`"malformed uuid \"" + t + "\""`):
  - 35 ASCII más un sustituto, con los guiones en su sitio. Hoy da 36 bytes con `?`.
  - 33 ASCII más un sustituto. Son los 36 bytes del análogo de Go.
  - Las dos variantes de 32.
  - Una entre llaves.
- Ajusta la fila 6 de `docs/correspondencias.md`: «corta en bytes como Go» deja de valer para el texto mal formado; remite a la fila nueva.

## 5. Barrido propio antes de entregar

- Programa desechable fuera del repositorio.
- Entradas: una válida por fábrica, con un sustituto alto suelto, uno bajo suelto y un par invertido, cada uno insertado y sustituido en cada posición.
- Destinos: las 17 fábricas de texto y las funciones públicas que reciben `String` (`Envelopes.clipBytes`, `Envelopes.envelopeKey`, `CheckDigits.validate`, `Phone` con código por defecto, `spec.TextField`).
- Clasifica cada resultado en uno de tres grupos, y ninguno más:
  - rechazado con excepción del dominio;
  - pasa tal cual, conservando el sustituto;
  - transformado.
- No puede quedar ninguno en «transformado» fuera de `envelopeKey`. Tampoco puede salir una excepción del JDK.
- Cada grupo lleva al menos una prueba JUnit que lo fija. Para «pasa tal cual» basta `Name`, `Description` y `Tag`, o lo que salga del barrido.
- Pon las cifras del barrido en la entrega.

## 6. Fila 20 en `docs/correspondencias.md` §3 (punto 4 del auditor)

Contenido mínimo:

- **Qué es.** Un `String` de Java puede llevar un sustituto suelto; un `string` de Go no tiene equivalente exacto. Lo más parecido son bytes que no son UTF-8.
- **Rechazado.** `Email` (`email/format`), `URL` (`url/format`) y `UUID` (`malformed uuid`, citando lo recibido). Añade los que el barrido confirme: `IBAN`, `Identification`, códigos ISO, `Phone`, `Date`, decimales.
- **Pasa tal cual.** El texto libre (`Name`, `Description`, `Remark` y lo que confirme el barrido), igual que Go acepta `NewName("Ana\xed\xa0\x80")`. Las medidas lo cuentan como un punto de código y 3 bytes (`GoText.runeCount`, `GoText.utf8Length`).
- **`Envelopes.envelopeKey` (`Envelopes.java:54`).** Para identidades de más de 64 bytes, la huella trata todo sustituto suelto como `?`. Dos identidades mal formadas que sólo difieran en el sustituto dan la misma clave, y también coinciden con la que lleva un `?` literal en ese sitio. Go distingue los bytes. Fíjalo con una prueba de caracterización.
- **Sobre `envelopeKey`, opinión.** Documentarlo y fijarlo basta, que es lo que pide el auditor. Quien controla la identidad ya puede repetirla, así que la colisión no da nada nuevo. Corregirlo exigiría una codificación propia y más superficie. Anótalo en `BACKLOG.md` e infórmalo a Javier como divergencia aceptada, junto con la 18 y la 19.

## 7. Cierre y cifras (punto 5 del auditor)

- `.\mvnw.cmd -q verify` sobre el commit final, con JDK 25.
- PIT de los cinco paquetes, no sólo de `domain` y `domain.vocab`:
  - `internal` cambia (`GoText`), y `domain.spec` y `domain.traits` dependen de él.
  - Así desaparece el apartado «no ejecutado».
- `internal` y `domain` deben seguir al 100 % de mutantes muertos.
- En `domain.vocab`, los supervivientes deben ser los mismos diez de §4.3 y los mismos cinco `TIMED_OUT`. Si aparece uno nuevo, mátalo con una prueba; no lo declares equivalente.
- Todas las cifras de JaCoCo y PIT del README y de §4.3 salen del commit final. En la vuelta 2 las de JaCoCo eran de un `verify` anterior a los commits; no lo repitas.
- Si un mutante sale `RUN_ERROR` por «Connection reset», repite la pasada y dilo. Al auditor ya le pasó con `ValidationException.java:51`.
- Comprueba otra vez: ninguna ruta local en lo versionado, `src/main` sólo importa el JDK, commits en español con la línea de coautoría.
- No toques `02-plan.md` ni `PULSO.md`.

## 8. En la entrega

- Tabla hallazgo → fichero y línea → prueba que lo fija.
- Resultado del barrido del punto 5, con cifras.
- Diferencial con Go de las pruebas positivas nuevas (pares válidos en `Email` y `URL`).
- Pendientes para la sesión que lanza: divergencias 18, 19 y 20, y la historia con la ruta de `59dbb14`.

## Ficheros

- `src/main/java/io/github/jhermoso/karpo/fw/internal/GoText.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/MailAddrSpec.java` (líneas 38, 86 y 184, y la cabecera)
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/URL.java` (línea 27)
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/Vocab.java` (línea 36)
- `src/main/java/io/github/jhermoso/karpo/fw/domain/UUID.java` (línea 84)
- `src/main/java/io/github/jhermoso/karpo/fw/domain/Envelopes.java` (línea 54)
- `docs/correspondencias.md` (filas 6 y 20, §4.3)
- `README.md`
- `BACKLOG.md`
