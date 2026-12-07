# Entrega del constructor — tarea «dominio» (vuelta 3, UTF-16 mal formado)

Los cinco puntos del auditor están resueltos y `carril/dominio` queda en `c4c2ed8`, con el árbol limpio. `.\mvnw.cmd -q verify` termina con código 0 y sin salida sobre ese commit, con JDK 25.0.5.1 y Maven 3.9.16.

Hay dos commits nuevos sobre `4ff91bd`, en español y con la línea de coautoría:

- `7b0548f`: código y pruebas.
- `c4c2ed8`: `docs/correspondencias.md`, `README.md` y `BACKLOG.md`.

## Hallazgo → código → prueba

| Hallazgo | Corrección | Prueba que lo fija |
|---|---|---|
| Ayudante común | `GoText.isWellFormed` (`internal/GoText.java`), con la forma que recomendó el asesor | `GoTextTest#isWellFormedRejectsLoneSurrogates`, `#isWellFormedAcceptsEverythingThatHasUtf8`, `#aLoneSurrogateCountsAsOneCodePointAndThreeBytes` |
| (1) `Email.of` aceptaba el sustituto suelto | `MailAddrSpec.parseAddress` devuelve vacío al principio si la cadena está mal formada. La cabecera del fichero dice ahora que la comprobación «invalid utf-8 in address» está adaptada. `isMultibyte` no se toca | `EmailTest#malformedUtf16IsNotAnAddress`: 9 negativas con `email/format` y el texto del mensaje, y 3 positivas con par válido |
| (2) `URL.of` lo convertía en `?` | `URL.of` rechaza con `url/format` tras `trimSpace` y antes de `GoUrl.parse`. El Javadoc de `Vocab.bytes` avisa del `?` | `URLTest#malformedUtf16IsRejectedInsteadOfBecomingAQuestionMark`: 11 negativas (host `http://good.com\uD800.evil.com/`, ruta, consulta, usuario, contraseña, fragmento, puerto, esquema, par invertido) y 2 positivas |
| (3) `UUID.parse` citaba `?` | `UUID.parse` rechaza tras quitar las llaves y antes de `getBytes`, citando lo recibido | `UUIDTest#parseRejectsMalformedUtf16QuotingWhatItReceived`: 8 entradas, cada una también entre llaves, con el mensaje exacto. `#parseStillCutsWellFormedSupplementaryTextInBytes` fija que un par válido sigue el camino de Go |
| Otros llamadores de `Vocab.bytes` | Sin cambio de código: `?` nunca valida | `IBANTest#malformedUtf16IsNeverALetterOrADigit`, `IdentificationTest#malformedUtf16IsNeverALetterOrADigit` (regla genérica, DNI y CIF españoles), `CheckDigitsTest#malformedUtf16NeverValidates` (las 13 claves) |
| Texto libre | Sin cambio de código: pasa tal cual | `TextTest#malformedUtf16PassesThroughFreeText` (`Name`, `Description`, `Remark`; y el rechazo de `Tag`, `Phone`, `Date`, `CountryCode` y `Decimals` citando lo recibido) |
| `Envelopes.envelopeKey` | Sin cambio de código: caracterizado | `EnvelopesTest#theFingerprintOfMalformedUtf16TreatsEveryLoneSurrogateAsAQuestionMark` y `#malformedUtf16PassesThroughWhenItFits` |
| (4) Fila en §3 | Fila 20 nueva en `docs/correspondencias.md`; la fila 6 remite a ella; `GoText.isWellFormed` figura en §2.1 | — |
| (5) Cifras | README y §4.3 actualizados | Ver «Comandos y resultados» |

Los mensajes de `IBAN`, `Identification` y `CheckDigits` no citan la entrada, así que nunca enseñan la vista con `?`.

## Barrido propio

Programa desechable fuera del repositorio, contra las clases compiladas del código final. Para cada destino, una entrada válida con un sustituto alto suelto, uno bajo suelto y un par invertido, insertados y sustituidos en cada posición.

- **Entradas:** 4.503, sobre 56 destinos. Son las 17 fábricas de texto (algunas con dos variantes), `UUID.parse` en sus tres formas, `Phone` con código por defecto, `TagSet.of`, `Actor.of`, `FactReference.of`, `Name.capitalizeWords`, `Envelopes.clipBytes`, `Envelopes.envelopeKey`, `CheckDigits.check` con sus 13 claves y los cinco operadores de `spec.TextField`.
- **Rechazado con excepción del dominio:** 2.199. `Email`, `URL`, `UUID`, `IBAN`, `Identification`, los cuatro códigos ISO, `Phone`, `Date`, `Decimals`, `Percentage`, `Money`, `Tag` y `TagSet`.
- **Pasa tal cual, con el sustituto conservado:** 813. `Name`, `Name.capitalizeWords`, `Description`, `Remark`, `Actor`, `FactReference`, `clipBytes` y `envelopeKey` cuando la identidad cabe.
- **Transformado:** 423, todas en `envelopeKey` con identidad de más de 64 bytes. Ninguna otra.
- **Sin texto que clasificar:** 1.068 (`CheckDigits.check` y `TextField` devuelven un enumerado o un booleano). `CheckDigits.check` nunca dio `VALID`. `TextField` sólo dio verdadero al comparar un valor consigo mismo.
- **Excepciones del JDK:** 0.
- **Mensajes con un `?` que no venía en la entrada:** 0. La entrada de `URL` ya llevaba un `?`, así que ahí esta comprobación no aplica; su mensaje lo fija `URLTest`.

## Diferencial con Go 1.27.0 (copia fijada)

Ejecutado con un programa desechable fuera del repositorio. Java coincide en todas las filas positivas.

| Entrada | Go | Java |
|---|---|---|
| `NewEmail("A😀B@Example.COM")` | `a😀b@example.com`, parte local `a😀b`, dominio `example.com` | igual |
| `NewEmail("a@x😀.com")`, `NewEmail("😀@x.com")` | aceptadas tal cual | igual |
| `NewEmail("a\xed\xa0\x80@x.com")`, `NewEmail("a@x\xed\xb0\x80.com")` | `email/format` | `email/format` para el sustituto suelto |
| `NewURL("http://x.com/a😀b?q=😀#f😀")` | `http://x.com/a%F0%9F%98%80b?q=😀#f%F0%9F%98%80`, host `x.com` | igual |
| `NewURL("http://x😀.com/")` | `http://x%F0%9F%98%80.com/`, host `x😀.com` | igual |
| `NewURL("http://u😀@x.com/")` | `url/format` | igual |
| `NewURL("http://x.com/a\xed\xa0\x80b")` | acepta: `http://x.com/a%ED%A0%80b` | rechaza el sustituto suelto (fila 20) |
| `NewName("Ana\xed\xa0\x80")` | acepta tal cual | acepta el sustituto suelto tal cual |
| `ParseUUID("018f4e2a-7b3c-7d1e-8f90-123456789\xed\xa0\x80")` | `malformed uuid`, citando la cadena sin guiones | `malformed uuid`, citando lo recibido con sus guiones (decisión nuestra, fila 20) |

## Comandos y resultados

- `.\mvnw.cmd -v`: Java version 25.0.5.1, Maven 3.9.16.
- `.\mvnw.cmd -q verify` sobre `c4c2ed8`: código 0, sin salida. Las cifras de JaCoCo son de esta ejecución.
- PIT 1.30.2 de los cinco paquetes, uno a uno, sobre `7b0548f`: código 0 los cinco. `c4c2ed8` sólo añade documentación, así que `src` es idéntico.
- Ningún `RUN_ERROR` ni «Connection reset» en las cinco pasadas; no hizo falta repetir ninguna.

| Paquete | Líneas (JaCoCo) | Ramas | Mutantes | Muertos | Supervivientes | Sin cobertura | Tiempo agotado |
|---|---|---|---|---|---|---|---|
| `internal` | 104 de 104 | 87 de 87 | 96 | 96 | 0 | 0 | 0 |
| `domain` | 308 de 310 | 108 de 108 | 166 | 166 | 0 | 0 | 0 |
| `domain.spec` | 329 de 329 | 148 de 149 | 262 | 262 | 0 | 0 | 0 |
| `domain.vocab` | 1.235 de 1.239 | 1.106 de 1.132 | 1.127 | 1.112 | 9 | 1 | 5 |
| `domain.traits` | 91 de 91 | 26 de 26 | 53 | 53 | 0 | 0 | 0 |

- **`domain.vocab`:** los 9 supervivientes y el mutante sin cobertura son los mismos diez equivalentes de §4.3; no aparece ninguno nuevo. Cuatro cambian de línea porque `MailAddrSpec.java` creció: 40→51, 57→68, 191→202 y 193→204. `GoUrl` 291, 361, 371 y 379 y `GoNetip` 69 y 132 siguen igual.
- **`TIMED_OUT`:** los mismos cinco. `Money.java:114`, `:119` y `:123` no cambian; los de `Vocab.unbytes` pasan de `:64` y `:66` a `:69` y `:71` por el Javadoc añadido.
- **Otras comprobaciones:** ninguna ruta local en lo versionado (sólo las tres líneas que describen la búsqueda); `src/main` sólo importa el JDK y el propio proyecto; no he tocado `02-plan.md` ni `PULSO.md`.

## No ejecutado

- La pasada de `domain.vocab` con `-DtimeoutFactor=4 -Dthreads=1` no se repitió en esta vuelta; la de ahora va con los valores por defecto. §4.3 y el README lo dicen así.
- Las tablas diferenciales `*-go.tsv` del repositorio no se han regenerado ni ampliado. Los casos nuevos van como pruebas JUnit con el resultado de Go citado, porque un sustituto suelto no se puede escribir en un fichero UTF-8.

## Desviaciones

- **Del contrato de Go.** Divergencia 20 nueva (UTF-16 mal formado), sin equivalente exacto en Go. Tiene dos puntos en los que Java no hace lo que el análogo de Go:
  - `URL.of` rechaza lo que Go escaparía.
  - `UUID.parse` cita lo recibido con sus guiones, no la cadena ya cortada.
- **De las directrices del asesor.** La función se llama `CheckDigits.check`, no `validate`. La positiva de `URL` cubre ruta, consulta y fragmento a la vez, más una de host.
- **De proceso.** Como en las vueltas anteriores: una sola sesión (Fable 5.2), sin subagentes por tarea.

## Pendiente para la sesión que lanza

- Informar a Javier de las divergencias 18, 19 y 20. De la 20, en particular, la colisión de la huella de `envelopeKey` con identidades mal formadas de más de 64 bytes: está aceptada, fijada con prueba y anotada en `BACKLOG.md`.
- Decidir si se reescribe la historia por la ruta local que sigue en `59dbb14`. La rama no está empujada.
- No he empujado ni abierto la PR.

## Ficheros

- `src/main/java/io/github/jhermoso/karpo/fw/internal/GoText.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/MailAddrSpec.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/URL.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/Vocab.java`
- `src/main/java/io/github/jhermoso/karpo/fw/domain/UUID.java`
- `src/test/java/io/github/jhermoso/karpo/fw/internal/GoTextTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/UUIDTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/EnvelopesTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/EmailTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/URLTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/IBANTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/IdentificationTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/CheckDigitsTest.java`
- `src/test/java/io/github/jhermoso/karpo/fw/domain/vocab/TextTest.java`
- `docs/correspondencias.md` (§2.1, filas 6 y 20, §4.3)
- `README.md`
- `BACKLOG.md`
