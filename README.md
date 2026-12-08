# karpo-fw-java

El framework de Karpo en Java: los mismos contratos que
[`karpo-fw-go`](https://github.com/jhermoso/karpo-fw-go) (DDD, CQRS y eventos), con forma de Java.
Lo que genera Theros para Java lo usa sólo como librería.

**Estado: dominio y aplicación portados.** Están el dominio completo (con `approval`), la capa de
aplicación (`application` y sus subpaquetes), eventos, mensajería y caché en memoria, registro,
métricas, trazas y JSON, con todas las pruebas de Go portadas a JUnit. Falta la persistencia SQL,
HTTP y el resto; véase `BACKLOG.md`.

Qué corresponde a qué en Go y en qué se aparta Java está en
[`docs/correspondencias.md`](docs/correspondencias.md).

## Cómo se comprueba

Hace falta un JDK 25 en `JAVA_HOME`. Maven lo trae el envoltorio.

```
./mvnw -q verify
```

(`.\mvnw.cmd -q verify` en Windows.) Si todo va bien no escribe nada. Compila con todos los avisos
como errores, pasa las pruebas con la región turca y exige con JaCoCo un 80 % de líneas en cada
paquete. El informe queda en `target/site/jacoco/index.html`.

La mutación se pasa aparte, paquete a paquete, porque tarda:

```
./mvnw -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=io.github.jhermoso.karpo.fw.domain.vocab.*" "-DtargetTests=io.github.jhermoso.karpo.fw.domain.vocab.*"
```

## Estado de las pruebas

Medido en el cierre de la tarea «dominio» (2026-12-07), con JaCoCo 0.8.16 y PIT 1.30.2:

| Paquete | Líneas cubiertas | Ramas cubiertas | Mutantes | Muertos | Supervivientes | Sin cobertura | Tiempo agotado |
|---|---|---|---|---|---|---|---|
| `internal` | 104 de 104 (100 %) | 87 de 87 | 96 | 96 | 0 | 0 | 0 |
| `domain` | 308 de 310 (99,4 %) | 108 de 108 | 166 | 166 | 0 | 0 | 0 |
| `domain.spec` | 329 de 329 (100 %) | 148 de 149 | 262 | 262 | 0 | 0 | 0 |
| `domain.vocab` | 1.235 de 1.239 (99,7 %) | 1.106 de 1.132 | 1.127 | 1.112 | 9 | 1 | 5 |
| `domain.traits` | 91 de 91 (100 %) | 26 de 26 | 53 | 53 | 0 | 0 | 0 |

Los 15 mutantes de `domain.vocab` que no mueren están examinados uno a uno: 9 supervivientes y el
que no tiene cobertura son equivalentes (ninguna entrada los distingue) y están en el código
traducido de Go, que se conserva literal (`GoUrl`, `GoNetip`, `MailAddrSpec`); los 5 de tiempo
agotado convierten un bucle en infinito (`Money.allocate`, `Vocab.unbytes`), así que la prueba los
detecta por no terminar (en una pasada anterior, repetidos con `-DtimeoutFactor=4 -Dthreads=1`,
siguieron sin acabar). La lista, con la razón de cada uno, está en
[`docs/correspondencias.md`](docs/correspondencias.md) §4.3.

## Referencia

Se porta desde `karpo-fw-go` v0.5.0 (commit `73b0cb00dc385b0d78bfd00878421dfe608c00c0`). Manda el
contrato, no la forma: mismos conceptos, mismas operaciones y misma semántica, escritos como Java
(`record`, `sealed`, excepciones, `Optional`). Cada divergencia está anotada en
`docs/correspondencias.md`.

## Decisiones de partida (Javier, 2026-12-07)

- Java 25 y Maven.
- Dependencias mínimas: Jackson (JSON), HikariCP (pool de conexiones), los drivers JDBC y JUnit en
  pruebas. El servidor HTTP es el del JDK, con enrutador propio.
- Cobertura con JaCoCo (80 %) y mutación con PIT.

## Orden de trabajo

1. **Dominio** (primera entrega): `domain`, `domain/vocab`, `domain/spec` y `domain/traits`, con
   sus pruebas portadas. **Hecho**.
2. Aplicación (con aprobaciones), eventos, mensajería en proceso, caché, tiempo y observabilidad
   (`log`, `metrics`, `trace`). **Hecho**. Los dobles de prueba en memoria viven en `src/test`.
3. Repositorios en memoria (`pkg/persistence/memory` de Go), persistencia SQL y su batería de
   conformidad.
4. Distribución (HTTP) y el resto.

## Licencia

GPL-2.0, como `karpo-fw-go`. Véase `LICENSE`. Incluye porciones derivadas de la biblioteca estándar de
Go, bajo BSD-3-Clause; véase `THIRD-PARTY-NOTICES.md`.
