package io.github.jhermoso.karpo.fw.trace;

import io.github.jhermoso.karpo.fw.domain.Context;

/**
 * Empieza spans. <strong>Concurrencia:</strong> una implementación debe admitir llamadas desde
 * varios hilos.
 */
public interface Tracer {

    /** Empieza un span con {@link StartConfig#DEFAULTS}. */
    default Started start(Context ctx, String name) {
        return start(ctx, name, StartConfig.DEFAULTS);
    }

    /** Empieza un span y devuelve el contexto que lo lleva. */
    Started start(Context ctx, String name, StartConfig config);

    /** Un trazador que no hace nada: devuelve el mismo contexto y un span vacío. */
    static Tracer noop() {
        return Traces.NOOP_TRACER;
    }

    /**
     * Lo que devuelve {@link #start}.
     *
     * @param context el contexto que lleva el span
     * @param span el span empezado
     */
    record Started(Context context, Span span) {
    }
}
