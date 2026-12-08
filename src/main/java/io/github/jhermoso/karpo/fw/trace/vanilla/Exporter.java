package io.github.jhermoso.karpo.fw.trace.vanilla;

/**
 * Recibe cada span muestreado al terminar. <strong>Concurrencia:</strong> debe admitir llamadas
 * desde varios hilos; se le llama sin ningún cerrojo del trazador cogido.
 */
@FunctionalInterface
public interface Exporter {

    void export(FinishedSpan span);
}
