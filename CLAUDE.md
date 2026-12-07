# CLAUDE.md — Karpo Java, el framework

## Qué es

`jhermoso/karpo-fw-java` (público, GPL-2.0): el framework de Karpo en Java. Tiene los mismos
contratos que [`karpo-fw-go`](https://github.com/jhermoso/karpo-fw-go) (DDD, CQRS y eventos),
con forma de Java. No contiene contextos de negocio: lo que Theros genera para Java lo usa sólo
como librería. El estado y el orden de trabajo están en `README.md` y en `docs/PULSO.md`.

## La referencia

Se porta desde **`karpo-fw-go` v0.5.0, commit `73b0cb00dc385b0d78bfd00878421dfe608c00c0`**.

- Se lee sólo desde una copia fijada en `.work/karpo-fw-go` (carpeta ignorada por git), nunca
  desde un árbol de trabajo que pueda estar en otro commit, y no se modifica. Se saca así:

  ```
  git clone https://github.com/jhermoso/karpo-fw-go .work/karpo-fw-go
  git -C .work/karpo-fw-go checkout --detach 73b0cb00dc385b0d78bfd00878421dfe608c00c0
  ```

- Cambiar de versión de referencia es una decisión de Javier y una tarea propia.

## Decisiones de partida (Javier, 2026-12-07)

- **Java 25 y Maven**, con su envoltorio (`mvnw`); no hace falta Maven instalado.
- **Dependencias mínimas:** Jackson (JSON), HikariCP (pool de conexiones), los drivers JDBC y
  JUnit en pruebas. El servidor HTTP es el del JDK, con enrutador propio.
- **Cobertura** con JaCoCo (80 %) y **mutación** con PIT, los dos como plugins de construcción.

## La regla de fidelidad

Manda el contrato, no la forma.

- **Mismo contrato que Go:** mismos nombres de concepto, mismas operaciones y misma semántica
  observable (redondeo y escala de los decimales, igualdad, orden, validaciones y sus mensajes
  de error cuando forman parte del contrato).
- **Forma idiomática de Java:** `record`, `sealed`, excepciones en vez de errores devueltos,
  `Optional`, genéricos con `Class<E>` donde Go usa el tipo en ejecución.
- **Cada divergencia se anota en `docs/correspondencias.md`**, con su porqué, en la misma rama
  que la introduce. Ese documento fija también las convenciones (contexto, excepciones,
  genéricos) que valen para el resto del framework: una tarea posterior las sigue, y cambiarlas
  es una decisión de Javier.
- **Cada prueba de Go** de un paquete portado tiene su equivalente en JUnit o una línea en
  `docs/correspondencias.md` que explica por qué no.

## Forma de trabajo

Está en `docs/FORMA-DE-TRABAJO.md`; se lee antes de empezar una tarea.

- En cada tarea nueva, antes de lanzar ningún rol y antes de editar nada, los dos cuestionarios
  a Javier (objetivos y calidad). Sin respuesta no se empieza.
- Una tarea mediana o grande se lleva con el workflow `.claude/workflows/cinco-roles.js`; una
  pequeña, con el mismo arnés desde la construcción.
- La memoria de cada tarea queda en `docs/trabajo/<tarea>/` y el tablero en `docs/PULSO.md`.

## Comprobar

```
.\mvnw.cmd -q verify
```

Con JDK 25 en `JAVA_HOME`. Compila, pasa todas las pruebas y exige con JaCoCo un 80 % de líneas
cubiertas por paquete; no debe imprimir fallos. En Linux o macOS, `./mvnw -q verify`.

- **Mutación** (PIT), paquete a paquete: la orden está en `docs/FORMA-DE-TRABAJO.md` §8. Tarda:
  en segundo plano.
- **Sólo documentación:** basta con que ningún enlace relativo apunte a un fichero que no existe.

## Reglas fijas

### Git

- **Una rama y una PR por tarea.** Las ramas se llaman `carril/<x>` y salen de `origin/main`.
  Los arreglos posteriores van en commits nuevos, sin reescribir lo empujado.
- **A `main` no se empuja nunca.** No se fuerza un push ni se saltan los hooks o la firma
  (`--no-verify`, `--force`).
- Fusionar una PR de código es cosa de Javier, salvo que él diga otra cosa.

### Código

- **Dependencias:** el framework sólo depende de lo que lista «Decisiones de partida»; en
  pruebas, JUnit; como plugins de construcción, los propios de Maven, JaCoCo y PIT (con su
  adaptador para JUnit). Cualquier otra, en cualquiera de los tres sitios, necesita el visto
  bueno de Javier.
- **El dominio es puro:** los paquetes de dominio sólo usan el JDK.
- **Secretos:** ninguno en código ni en configuración.
- **Público:** el repositorio lo es. No se escriben en él datos personales, rutas de un equipo
  concreto ni nada de repositorios privados.
- **Sencillez:** la implementación más sencilla que cumpla; las dudas de diseño se resuelven
  antes de escribir código.
- **Idioma:** documentación, comentarios, commits y PR en español; identificadores y nombres de
  prueba en inglés.

## Cómo informar a Javier

- **Siempre en español**, también al resumir lo que un subagente o una herramienta dijo en inglés.
- Informes cortos. Lo primero, el resultado; después, lo que no se ha ejecutado o comprobado.
- Cada informe que cierra una tarea termina con **un comando que él pueda ejecutar** y lo que
  debería ver.
- Como mucho tres decisiones por mensaje, y sólo las de producto o las irreversibles.
