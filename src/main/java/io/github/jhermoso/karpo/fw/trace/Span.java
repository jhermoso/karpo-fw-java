package io.github.jhermoso.karpo.fw.trace;

/**
 * Un tramo de una traza. <strong>Concurrencia:</strong> una implementación debe admitir llamadas
 * desde varios hilos.
 */
public interface Span {

    SpanContext spanContext();

    void setName(String name);

    /** Añade pares clave-valor. */
    void setAttributes(Object... kv);

    void recordError(Throwable error);

    /** Termina el span. Sólo cuenta la primera llamada. */
    void end();
}
