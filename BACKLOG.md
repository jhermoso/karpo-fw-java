# Pendiente

Lo que se sabe que falta y no entra en la tarea en curso. Cada línea dice de dónde sale.

## Del dominio (tarea «dominio»)

- **JUnit 6:** se usa JUnit 5.14.5 porque `pitest-junit5-plugin` 1.2.3 es anterior a JUnit 6 y su
  compatibilidad no consta. Pasar a la 6 cuando el adaptador de PIT la admita.
- **Cancelación y plazo de `Context` hacia fuera:** ya existen (tarea «aplicacion», divergencia 21);
  falta mapearlos a la interrupción de hilos y a los tiempos de espera de JDBC cuando llegue la
  persistencia.
- **Medir la traza de `ValidationException`:** cada validación fallida paga la traza de la
  excepción. Si un importador con muchas filas inválidas lo nota, medir (pide JMH, que es una
  dependencia nueva y por tanto una decisión de Javier) y, si procede, suprimirla.
- **Persistencia y `Optional.empty()`:** el JSON ya fija `""`/omitido (regla 14 de §1.4 de
  `docs/correspondencias.md`); falta hacer lo mismo con `NULL` en la capa SQL.
- **Avisos de licencia en el artefacto:** incluir `THIRD-PARTY-NOTICES.md` en el `jar` cuando se
  publique un artefacto.
- **Capa HTTP:** decidir cómo se presenta una `ValidationException` sin errores de campo.
- **Proponer en `karpo-fw-go` que `NewRegionCode` rechace el espacio antes del guion** (`"ES -MD"`):
  hoy lo acepta y `Country()` devuelve un país que no existe. Cuando Go lo cambie, Java le sigue y
  la divergencia 18 de `docs/correspondencias.md` desaparece.
- **Proponer en `karpo-fw-go` que `NewURL` rechace la URL que no se vuelve a analizar una vez
  escrita** (`http://[fe80::1%25ñ]/`, zona IPv6 no ASCII): hoy guarda lo escrito sin
  volver a analizarlo y devuelve una URL cuyo `Parsed()` es nil. Java ya la rechaza con `url/format`
  (divergencia 19); cuando Go lo cambie, la divergencia desaparece.
- **Proponer en `karpo-fw-go` (tarea «aplicacion»):** un constructor validado para
  `authz.Context` (Java lo exige al construirlo); lo que recoge la divergencia 26 de
  `docs/correspondencias.md`; y fijar a propósito las formas JSON que hoy son accidentales
  (§1.4), para que dejen de ser divergencias posibles.
- **Huella de `Envelopes.envelopeKey` con UTF-16 mal formado:** para una identidad de más de 64
  bytes, la huella trata todo sustituto suelto como `?`, así que dos identidades mal formadas que
  sólo difieran en él comparten clave (divergencia 20 de `docs/correspondencias.md`, fijada con
  una prueba de caracterización). Aceptado: quien controla la identidad ya puede repetirla. Si
  algún día importa, decidir entre rechazar la identidad mal formada o darle una codificación
  propia a la huella.
