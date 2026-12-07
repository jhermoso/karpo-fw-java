# karpo-fw-java

El framework de Karpo en Java: los mismos contratos que
[`karpo-fw-go`](https://github.com/jhermoso/karpo-fw-go) (DDD, CQRS y eventos), con forma de Java.
Lo que genera Theros para Java lo usa sólo como librería.

**Estado: se está empezando.** Todavía no hay código.

## Referencia

Se porta desde `karpo-fw-go` v0.5.0 (commit `73b0cb00dc385b0d78bfd00878421dfe608c00c0`). Manda el
contrato, no la forma: mismos conceptos, mismas operaciones y misma semántica, escritos como Java
(`record`, `sealed`, excepciones, `Optional`). Cada divergencia se anotará en
`docs/correspondencias.md`.

## Decisiones de partida (Javier, 2026-12-07)

- Java 25 y Maven.
- Dependencias mínimas: Jackson (JSON), HikariCP (pool de conexiones), los drivers JDBC y JUnit en
  pruebas. El servidor HTTP es el del JDK, con enrutador propio.
- Cobertura con JaCoCo (80 %) y mutación con PIT.

## Orden de trabajo

1. **Dominio** (primera entrega): `domain`, `domain/vocab`, `domain/spec` y `domain/traits`, con
   sus pruebas portadas.
2. Aplicación, eventos y repositorios en memoria.
3. Persistencia SQL y su batería de conformidad.
4. Distribución (HTTP), observabilidad y el resto.

## Licencia

GPL-2.0, como `karpo-fw-go`. Véase `LICENSE`. Incluye porciones derivadas de la biblioteca estándar de
Go, bajo BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md`.
