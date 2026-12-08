## Resultado

El bloqueante está resuelto: el mutante de `Context.java:314` ya no sobrevive. Va en el commit nuevo `055b9fa`, encima de `69167a6`. No he empujado nada.

- **Prueba nueva, `ContextTest#awaitDoneStopsAtMaxWhenTheDeadlineIsFurther`, con `@Timeout(10)`.** Crea un contexto con plazo de 1 h y llama a `awaitDone(30 ms)`, que debe:
  - devolver `false`;
  - tardar al menos 30 ms y menos de 5 s;
  - dejar el contexto vivo, con más de 59 min de plazo por delante.

  Mata el mutante `end - now` → `end + now`, que PIT da ahora como TIMED_OUT, es decir, detectado.
- **`aDeadlineEndsTheContextByItself`** mide ahora cuánto tarda `awaitDone` y exige menos de 2 s. Así el mutante simétrico, `deadline + now`, lo mata una aserción y no sólo el tiempo.
- **Comentario de `GoFloat.java:69-71`.** Ahora dice «±MIN_VALUE y ±2·MIN_VALUE» y que en los dos casos el redondeo acierta: «9.9E-324» redondea a 10, que da 1e-323. Coincide con la §4.6.
- **§4.6 de `docs/correspondencias.md`.** He cambiado la fila TIMED_OUT de `Context` por las líneas de esta ejecución y he añadido una nota con:
  - la fecha (2026-12-08) y de qué árbol salen las cifras;
  - que los mutantes que dependen del reloj (`:192`, `:264`, `:284`, `:310`) salen unas veces TIMED_OUT y otras KILLED, y en los dos casos quedan detectados;
  - qué prueba mata cada mutante de `:314`.
- **`retainedChildren()` (Context.java:150-158).** Lo dejo como está. Es privado de paquete y está documentado, y es la forma más sencilla de probar que `close()` suelta al hijo. Comprobarlo con reflexión o con referencias débiles sería más frágil.

### Cifras de PIT, tal como salieron (PIT 1.30.2, JDK 25.0.5)

| Ejecución | Muertos | Supervivientes | TIMED_OUT | Sin cobertura |
|---|---|---|---|---|
| `domain.Context*`, 1.ª | 75 | 2: `:165`, `:231` | 7 | 0 |
| `domain.Context*`, 2.ª | 75 | 2: `:165`, `:231` | 7 | 0 |
| `internal.GoFloat*` | 58 | 4: `:26`, `:57`, `:72`, `:91` | 0 | 0 |

- Los 7 TIMED_OUT de `Context` fueron los mismos en las dos ejecuciones: `:290`, `:314` (tres), `:319`, `:320` y `:321`.
- Todos los supervivientes son los equivalentes que ya estaban anotados en la §4.6.

### Comprobación

`.\mvnw.cmd -q verify` con JDK 25.0.5 termina con código 0 y no imprime nada.

## Lo que no se ha ejecutado o comprobado

- En esta vuelta sólo he pasado PIT por `domain.Context*` e `internal.GoFloat*`. Para los demás paquetes valen las cifras de la §4.6, que el auditor ya comprobó en `69167a6`.
- En el entorno, `JAVA_HOME` apuntaba al JDK 11. He ejecutado todo con `<JDK 25>`.

## Para comprobarlo

```
git log --oneline -2; $env:JAVA_HOME='<JDK 25>'; .\mvnw.cmd -q verify
```

Deberías ver `055b9fa` encima de `69167a6`, y que `verify` termina sin imprimir nada.
