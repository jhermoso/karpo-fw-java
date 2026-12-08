package io.github.jhermoso.karpo.fw.metrics;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Un contador: sólo crece. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface Counter {

    /** Suma {@code n} a la serie de esas etiquetas (pares clave-valor). */
    void add(Context ctx, double n, String... labels);
}
