package io.github.jhermoso.karpo.fw.metrics;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Un histograma: reparte observaciones en cubos. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface Histogram {

    /** Apunta la observación {@code v} en la serie de esas etiquetas (pares clave-valor). */
    void record(Context ctx, double v, String... labels);
}
