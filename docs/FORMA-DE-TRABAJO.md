# Forma de trabajo: roles, auditores y asesor

Fecha: 2026-12-07. Estado: vigente.

Cómo se lleva en `karpo-fw-java` una tarea mediana o grande, de la forma más autónoma posible. Es
la forma de trabajo que Javier usa en sus otros proyectos (nació en Karpo Go), adaptada a un
framework Java: cada rol tiene **su propio auditor** y hay un **asesor** al que todos pueden
consultar.

El arnés que la ejecuta es el workflow `.claude/workflows/cinco-roles.js`. Los roles son agentes
de `.claude/agents/`. La lanza la sesión que lleva la tarea, en su rama `carril/*`.

## 0. Antes de empezar: los dos cuestionarios

En **cada tarea nueva**, antes de lanzar ningún rol y antes de editar nada, la sesión que la
lleva hace a Javier dos cuestionarios con la herramienta AskUserQuestion, en dos llamadas
seguidas. Vale para las tareas pequeñas, medianas y grandes.

- **Tarea nueva** es un encargo con un resultado propio. No lo son una pregunta, una corrección
  de la tarea en curso ni un relanzamiento tras una parada: esos reutilizan las respuestas.
- Las opciones se redactan para esa tarea, con la recomendada primero. Javier siempre puede
  escribir otra respuesta.
- Los roles no preguntan a Javier: lo hace sólo la sesión que lanza.
- **Sin respuesta no se empieza.** Si no hay nadie que conteste (una ejecución programada), la
  tarea se para y se dice. Nunca se rellenan las respuestas por Javier.
- Si otra sesión ya hizo los cuestionarios de esa tarea y están escritos en
  `docs/trabajo/<tarea>/00-cuestionarios.md`, no se repiten: se usan ésos.

**Cuestionario 1, objetivos** (primero, porque la exigencia depende de ellos):

1. Qué resultado concreto se quiere.
2. Qué queda dentro y qué fuera del alcance (selección múltiple).
3. Cómo se comprueba que está hecho: la orden y lo que debe verse.
4. Qué restricciones hay: compatibilidad, plazo, gasto de tokens, lo que no se toca.

**Cuestionario 2, calidad exigida a los auditores** en este caso:

1. Nivel general: **Estándar** (los criterios de §5, recomendado), **Estricto** o **Prototipo**.
2. Pruebas: lo de §5 (cobertura del 80 % y mutación), más que eso (umbral y paquetes) o sólo
   pruebas del cambio.
3. Qué pesa más si hay que elegir (selección múltiple): corrección, sencillez, rendimiento,
   seguridad.
4. Revisión específica del tipo de tarea: en un porte, la fidelidad al contrato de
   `karpo-fw-go`; en documentación, para quién; en devops, cómo se deshace.

Las respuestas se escriben literales y se pasan al arnés en `objetivos` y `calidad` (§7). Quedan
en `docs/trabajo/<tarea>/00-cuestionarios.md`.

## 1. Cuándo se usa

| Tarea | Cómo se lleva |
|---|---|
| **Mediana o grande:** portar un paquete de `karpo-fw-go`; un cambio de un contrato público o de una convención de `docs/correspondencias.md`; un cambio del esqueleto de construcción (`pom.xml`, plugins); o un diseño con más de una salida razonable | Los cinco roles completos, con el arnés |
| **Pequeña:** un arreglo localizado, una fila de documentación, una prueba que faltaba | Sólo constructor y auditor de construcción (la revisión independiente), con el mismo arnés desde la construcción (§7); también escribe memoria y pulso |

Si hay duda, se cuenta como mediana.

## 2. Los roles

| Rol | Agente | Qué entrega | Su auditor |
|---|---|---|---|
| **Analista** | `analista` | La situación de partida, comprobada en este repositorio y en la copia fijada de `karpo-fw-go` (`.work/karpo-fw-go`, nunca otro árbol de trabajo): tipos, operaciones, semántica y el inventario de las pruebas de Go; las convenciones Go↔Java que la tarea obliga a fijar; y las fuentes, patrones y ejemplos de prestigio reconocido para el objetivo, cada uno con su referencia | `auditor-analisis` |
| **Planificador** | `planificador` | Un plan escrito con **al menos tres niveles de consecuencias**: (1) los paquetes afectados; (2) los artefactos y los patrones obligatorios; (3) las librerías. Incluye el reparto en tareas, el modelo y el esfuerzo de cada una, y el diseño detallado | `auditor-plan` |
| **Constructor** | `constructor` | El plan ejecutado: divide el trabajo, lo delega en subagentes con brief cerrado y el modelo que diga el plan, y deja la rama lista para fusionar | `auditor-construccion` |
| **Auditor** | `auditor-*` | Un veredicto por vuelta: aprobado o no, con hallazgos concretos y lo que falta para aprobar | — |
| **Asesor** | `asesor` (modelo `fable`, esfuerzo medio) | Respuestas a las consultas de cualquier otro rol, auditores incluidos | — |
| **Cronista** | `cronista` (modelo `sonnet`, esfuerzo medio) | `docs/PULSO.md` reescrito en la rama de la tarea, al cerrarla (§4) | — (lo lee la sesión que lanzó el arnés antes del commit) |

## 3. El bucle de cada rol

1. El rol entrega su trabajo y, si las tiene, una lista de **consultas al asesor**.
2. Si hay consultas, las contesta el asesor y el rol rehace su entrega con las respuestas.
3. El auditor lee la entrega **sin las conclusiones del autor sobre su propia calidad** y da un
   veredicto. El auditor también puede consultar al asesor.
4. Si no aprueba, el rol rehace la entrega con los hallazgos. **Como mucho tres vueltas**.
   - **Desde el segundo suspenso**, antes de rehacer, el asesor lee los hallazgos y da
     directrices al rol.
   - **Si a la tercera vuelta sigue sin aprobar, arbitra la sesión que lanzó el arnés.** Lo que
     se pueda comprobar en el repositorio lo resuelve con lo que diga la realidad; si un punto le
     ofrece dudas, consulta antes al asesor. Corrige la entrega y le da al auditor **una vuelta más**.
   - Si tampoco aprueba en esa vuelta, o si la discrepancia es de producto o irreversible,
     decide Javier, que recibe el desacuerdo resumido.
5. **Devolver a un rol anterior.** Un auditor puede indicar en su veredicto (campo `origen`) que el
   fallo nace en un rol anterior. El asesor da directrices para corregirlo y el bucle de ese rol
   se repite con los hallazgos y las directrices; después vuelven a ejecutarse los roles que lo
   siguen. Como mucho, una devolución por tarea; la segunda para y decide Javier.

El orden es analista → planificador → constructor. Cada rol empieza con la entrega aprobada del
anterior.

## 4. Memoria de trabajo

Cada tarea escribe en `docs/trabajo/<tarea>/`:

- `00-cuestionarios.md`: las respuestas de Javier a los dos cuestionarios de §0;
- `01-analisis.md`, `02-plan.md` y `03-construccion.md`: la entrega aprobada de cada rol;
- `veredictos.md`: cada veredicto de cada vuelta;
- `consultas.md`: cada consulta al asesor y su respuesta.

El plan aprobado **es** la memoria de diseño: se escribe para que otra sesión pueda ejecutarlo
sin esta conversación. Las convenciones que una tarea fija para el resto del framework no se
quedan sólo aquí: pasan a `docs/correspondencias.md`.

### El pulso

`docs/PULSO.md` es el tablero del repositorio: lo lee un panel que junta los de todos los
proyectos de Javier, así que su formato es fijo. Lo reescribe el **cronista** en la última fase
del arnés, «Pulso», después de «Memoria», en la rama de la tarea, para que entre con su PR. Lee
el pulso anterior, la memoria de la tarea, el `git log`, el «Orden de trabajo» del `README.md` y,
si existe, `BACKLOG.md`.

```
# Pulso de Karpo Java (framework)
Actualizado: AAAA-MM-DD · por: <quién> · commit: <hash corto>
## Hecho últimamente
## En curso
## Falta, por orden
## Espera a Javier
## Demo
```

Las reglas del formato son éstas, y nada más:

1. La primera línea es exactamente `# Pulso de Karpo Java (framework)`, sin espacios detrás.
2. La segunda es `Actualizado: AAAA-MM-DD · por: <quién> · commit: <hash corto>`, con una fecha
   que exista y con esos espacios y esos separadores, ni más ni menos. Tras `por: ` y tras
   `commit: ` vale cualquier texto que no esté vacío y que no empiece por un espacio.
3. Los títulos son los cinco de arriba, en ese orden, y no hay ningún otro, de ningún nivel.
   Entre la segunda línea y el primer título no hay nada.
4. «Hecho últimamente» lleva entre 1 y 10 líneas. Cada una empieza por `- AAAA-MM-DD · `, con una
   fecha que exista, y van de la más reciente a la más antigua (dos pueden llevar la misma fecha).
5. «Falta, por orden» es una lista numerada `1. `, `2. `… seguida desde 1. Puede estar vacía.
6. En «En curso», «Espera a Javier» y «Demo», cada línea empieza por `- `. Pueden estar vacías
   (el cronista escribe `- Nada` en «En curso» cuando no hay nada).
7. No hay líneas en blanco, tampoco al final. Una línea que sólo tiene espacios cuenta como en
   blanco.

- **En este repositorio no hay prueba automática del formato.** En los proyectos donde nació
  este arnés lo vigila una prueba propia; aquí todavía no se ha escrito. El cronista repasa las
  siete reglas antes de terminar, y la sesión que lanzó el arnés lee el pulso y las repasa otra
  vez antes de incluirlo, con la memoria, en el commit de cierre de la tarea. Si no las cumple,
  corrige el pulso o vuelve a pasar el cronista (`desde: "pulso"`, §7).
- **Si al fusionar hay conflicto en `docs/PULSO.md`**, no se resuelve a mano: se trae `main` a la
  rama quedándose con el pulso de `main` y se vuelve a pasar el cronista (`desde: "pulso"`, §7).

## 5. Criterios de aprobación de cada auditor

Los que fijó Javier para Karpo Go el 2026-11-27, trasladados a Java. No se cambian sin él.

**La exigencia de cada tarea la fija Javier en el cuestionario de calidad (§0)**, y manda sobre
las cifras y los niveles de esta sección:

- **Estándar:** esta sección tal cual.
- **Estricto:** esta sección más lo que pidan las respuestas.
- **Prototipo:** se puede prescindir de la cobertura mínima y de la mutación, salvo que las
  respuestas digan otra cosa. El veredicto dice lo que no se ha exigido.

Ningún nivel rebaja las «Reglas fijas» de `CLAUDE.md`, la orden de «Comprobar» sin fallos para
fusionar, ni la obligación de decir lo que no se ha ejecutado. Cada auditor juzga además que la
entrega cumple los objetivos del cuestionario 1.

### Auditor de análisis

- La situación de partida está comprobada, no supuesta: los ficheros, paquetes y órdenes citados
  existen y dicen lo que dice el análisis. Lo de `karpo-fw-go` se cita desde su copia fijada
  (`.work/karpo-fw-go`, en el commit de `CLAUDE.md`), nunca desde otro árbol de trabajo.
- El inventario de lo que se porta está completo: los tipos y las operaciones públicas de cada
  paquete de Go del alcance, y sus pruebas, fichero a fichero.
- Cada patrón o fuente lleva su referencia (especificación, documentación del JDK, libro o
  proyecto reconocido) y dice por qué encaja aquí.
- Separa los hechos de las opiniones, y nombra lo que no ha podido comprobar.

### Auditor de plan

- Los tres niveles están completos: paquetes afectados; artefactos y patrones obligatorios; y
  librerías con su comparación de coste, complejidad, funcionalidad y licencia.
- **Respeta la regla de fidelidad de `CLAUDE.md`:** mismo contrato que `karpo-fw-go` (mismos
  nombres de concepto, mismas operaciones y misma semántica), con forma idiomática de Java
  (`record`, `sealed`, excepciones, `Optional`). Cada divergencia tiene su fila prevista en
  `docs/correspondencias.md`, con su porqué. Si se aparta del contrato, lo justifica, y la única
  justificación válida es que seguirlo añade complejidad innecesaria; la desviación se informa a
  Javier.
- Respeta las convenciones ya fijadas en `docs/correspondencias.md`; cambiar una es una decisión
  para Javier.
- Cada prueba de Go de los paquetes portados tiene su equivalente previsto en JUnit, o el motivo
  por el que no lo tiene.
- Cada tarea del reparto dice qué modelo y qué esfuerzo usa, y por qué, con un brief cerrado. El
  plan más barato que cumple es el mejor.
- Ninguna dependencia fuera de la lista de `CLAUDE.md` sin el visto bueno de Javier: si el plan
  la necesita, la deja como decisión para él.
- El diseño basta para construir sin preguntar.

### Auditor de construcción

- **Cada cambio de comportamiento tiene su prueba**, también el caso negativo (una entrada
  inválida lanza su excepción, con sus datos).
- La orden de «Comprobar» de `CLAUDE.md` (`.\mvnw.cmd -q verify`, con JDK 25) termina sin
  fallos: compila, pasa todas las pruebas y cumple el umbral de JaCoCo. Si la rama sólo cambia
  documentación, la orden no se corre: basta con que ningún enlace relativo esté roto, y la
  entrega trae la salida del `git diff --name-only` que lo demuestra.
- **Cobertura mínima del 80 %** de líneas en cada paquete tocado, medida con JaCoCo (la exige la
  propia orden de «Comprobar»). Si un paquete tocado ya estaba por debajo antes de la tarea,
  basta con que el código nuevo esté cubierto y la cifra del paquete no baje; el déficit
  anterior se anota en `BACKLOG.md`.
- **Pruebas de mutación** sobre los paquetes de lógica tocados, con PIT, paquete a paquete (§8).
  Un mutante que ninguna prueba alcanza (`NO_COVERAGE`) cuenta como superviviente. Un mutante
  vivo en código anterior a la tarea, del que el cambio no depende, cuenta como explicado si se
  lista en `BACKLOG.md` con su fichero, su línea y su tipo. Un mutante equivalente (ningún caso
  observable lo distingue) cuenta como explicado si la entrega dice por qué lo es. Un
  superviviente sin explicar impide aprobar. Si PIT no arranca, la mutación figura como «no
  ejecutada», nunca como aprobada.
- **Fidelidad:** el código sigue el contrato de `karpo-fw-go`, como en el auditor de plan. Cada
  prueba de Go de los paquetes portados tiene su equivalente en JUnit o una línea en
  `docs/correspondencias.md` que explica por qué no. Cada desviación se justifica por
  complejidad innecesaria y se informa a Javier.
- Ninguna dependencia fuera de la lista de `CLAUDE.md`.
- La revisión de corrección no deja hallazgos abiertos.
- `docs/correspondencias.md`, el `README.md` si cambia el estado y, si toca, `BACKLOG.md`
  cambian en la misma rama.

### Criterios por tipo de tarea

| Tipo | Qué añade el auditor de construcción |
|---|---|
| Implementación | Lo de arriba |
| Testing | Las pruebas nuevas matan mutantes que antes sobrevivían; no se aceptan pruebas que nada puede hacer fallar |
| DevOps | El cambio se puede deshacer y no deja secretos en código ni en configuración |
| Documentación | Ningún enlace relativo roto; responde a quien la va a leer |

## 6. El asesor

- Lo ejecuta el modelo más avanzado disponible: hoy **Fable 5.2 (`claude-fable-5-2`), con
  esfuerzo medio**.
- Está a disposición de todos los roles, auditores incluidos. Responde consultas concretas, no hace
  el trabajo de otro rol.
- Cada respuesta separa lo que sabe con seguridad de lo que es su opinión, y da referencias.

## 7. Cómo se lanza

Desde la sesión que lleva la tarea, se ejecuta el workflow `cinco-roles` con:

```json
{"tarea": "<slug>", "objetivo": "<qué hay que conseguir>", "tipo": "implementacion|testing|devops|documentacion", "carpeta": "<ruta absoluta del repositorio o del worktree>", "rama": "carril/<x>", "fecha": "AAAA-MM-DD", "objetivos": "<preguntas y respuestas del cuestionario 1>", "calidad": "<preguntas y respuestas del cuestionario 2>"}
```

- **`objetivos` y `calidad`** son obligatorios (§0): sin ellos el arnés no arranca. En un
  relanzamiento se pasan los mismos.
- **`carpeta`** es la carpeta de la tarea, con su rama `carril/*` creada desde `origin/main`.
  Los roles leen allí sus definiciones (`.claude/agents/`), así que el arnés funciona aunque la
  sesión que lo lanza no tenga los agentes registrados. La copia fijada de `karpo-fw-go` tiene
  que estar en `.work/karpo-fw-go` antes de lanzar (se saca como dice `CLAUDE.md`); un worktree
  nuevo no la tiene.
- **Desde dónde se lanza:** desde una sesión situada en la carpeta de la tarea. Los agentes del
  arnés no pueden escribir en otro worktree que el de la sesión que lo lanza: si no coinciden, la
  memoria no se escribe. Por eso el resultado del arnés trae también `memoria` (fichero y texto),
  y la sesión la escribe tal cual.
- **Cómo se pasa el script:** si la sesión no puede leer el fichero, se pasa entero en `script`;
  si puede, la ruta en `scriptPath`.
- Los dos cuestionarios (§0) van antes de cualquiera de las formas de lanzar que siguen, salvo
  «Sólo el pulso».
- **`fecha`** (AAAA-MM-DD, la de hoy: el script no puede leer el reloj), **`por`** (quién firma el
  pulso) y **`notas`** (lo que el cronista deba saber y no esté en la memoria ni en el `git log`)
  son para la fase «Pulso».
- **Tarea pequeña:** el mismo arnés con `"desde": "construccion"` y, en `previo`, el encargo
  cerrado (qué, dónde, cómo se comprueba), que hace de plan. Pasan el constructor y el auditor de
  construcción, y se escriben la memoria y el pulso.
- **Parar antes de construir:** `"hasta": "plan"` (o `"analisis"`) termina con esa entrega
  aprobada, la memoria y el pulso, para que Javier dé el visto bueno. Se sigue con
  `"desde": "construccion"` y el plan en `previo`.
- **Sólo el pulso:** `"desde": "pulso"` pasa únicamente el cronista (tras un conflicto al
  fusionar, o para anotar algo que no es una tarea, dicho en `notas`).
- **El arbitraje de §3 lo hace la sesión que lanzó el arnés.** El arnés devuelve `parada` con los
  hallazgos. La sesión arbitra y relanza desde la fase parada con `desde` (`"plan"` o
  `"construccion"`), `previo` (la entrega aprobada del rol anterior) y `arbitrada` (la entrega
  corregida, que el auditor juzga primero).
- Para Javier, la sesión que lanzó el arnés redacta las desviaciones, las paradas y las
  decisiones que le tocan, como dice `CLAUDE.md`, «Cómo informar a Javier».

Javier se entera de las paradas, de las desviaciones del contrato y del resultado. Las decisiones
técnicas reversibles las toman los roles y quedan en la memoria de trabajo.

## 8. Decisiones técnicas tomadas al montarlo

- Modelos: el asesor usa `fable` con esfuerzo medio (el script lo pasa en las opciones de cada
  llamada y `asesor.md` lo declara con el alias; el ID completo es `claude-fable-5-2`). Los
  auditores, el modelo de la sesión con esfuerzo alto. El analista, el planificador y el
  constructor, el de la sesión. Los subagentes del constructor, el que diga el plan.
- Cobertura: JaCoCo (EPL-2.0), como plugin de construcción. Su comprobación va ligada a la fase
  `verify` de Maven con un mínimo del 80 % de líneas por paquete, así que la orden de
  «Comprobar» falla si un paquete baja de ahí. El informe queda en `target/site/jacoco/`.
- Mutación en Java: PIT (`pitest-maven`, Apache-2.0), como plugin de construcción con su
  versión fijada en `pom.xml`; no entra en las dependencias del framework. Se ejecuta desde la
  raíz, **paquete a paquete** y nunca sobre todo el proyecto:
  `.\mvnw.cmd -q test-compile org.pitest:pitest-maven:mutationCoverage "-DtargetClasses=<paquete>.*" "-DtargetTests=<paquete>.*"`.
  Un patrón `<paquete>.*` alcanza también a sus subpaquetes: si los tiene, se excluyen con
  `-DexcludedClasses` para medirlos aparte. Los nombres de las opciones se confirman con la
  documentación de PIT de la versión fijada. El informe queda en `target/pit-reports/`. Un
  mutante `TIMED_OUT` se repite con `-DtimeoutFactor` mayor y `-Dthreads=1`; si sigue sin acabar,
  no impide aprobar, pero se enumera. Si PIT no arranca (por ejemplo, porque su versión no
  entiende el bytecode del JDK 25), la mutación figura como «no ejecutada», nunca como aprobada.
- El cronista usa `sonnet` con esfuerzo medio: resume, no diseña. El constructor no empuja ni
  abre la PR; el commit de cierre (memoria y pulso), el push y la PR son de la sesión que lanzó el
  arnés.
- El pulso no tiene prueba automática en este repositorio (§4): el formato se repasa a mano.
- No se han instalado hooks: los de los proyectos de origen dependen de reglas y rutas propias
  de ellos. Las reglas fijas de `CLAUDE.md` las cumplen los roles y las revisa el auditor.
- Una devolución a un rol anterior por tarea; la segunda la decide Javier.
- El auditor lee la entrega sin la valoración que hace el autor de su propio trabajo.

## Para comprobarlo

```
node -e "new (Object.getPrototypeOf(async()=>{}).constructor)(require('fs').readFileSync('.claude/workflows/cinco-roles.js','utf8').replace('export const','const'))"
ls .claude/agents
```

No debe imprimir errores, y la carpeta debe listar los ocho roles: `analista`, `asesor`,
`auditor-analisis`, `auditor-construccion`, `auditor-plan`, `constructor`, `cronista` y
`planificador`.
