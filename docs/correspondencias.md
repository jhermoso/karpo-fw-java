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
| `GoText.compareCodePoints` | `strings.Compare`, `<` entre cadenas |
| `GoText.quote` | `%q` de `fmt` |
| `GoText.isControl`, `containsControl` | `unicode.IsControl`, `strings.ContainsFunc(s, unicode.IsControl)` |

## 3. Divergencias

Se completa al cerrar la tarea.

## 4. Pruebas

Se completa al cerrar la tarea.

## 5. Pendiente

- `pkg/domain/approval`: **no portado** (fuera del alcance de la primera entrega).
- Serialización JSON y de texto (`MarshalJSON`, `MarshalText` y sus inversas): llegará con Jackson.
