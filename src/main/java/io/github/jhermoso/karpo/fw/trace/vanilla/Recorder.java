package io.github.jhermoso.karpo.fw.trace.vanilla;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Un exportador que guarda en memoria los últimos spans, para pruebas y diagnóstico.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; todo su estado se toca con su cerrojo.
 */
public final class Recorder implements Exporter {

    private static final int DEFAULT_LIMIT = 1024;

    private final int limit;
    private final ArrayDeque<FinishedSpan> spans = new ArrayDeque<>();

    /** @param limit cuántos spans guarda como mucho; {@code <= 0} son 1024 */
    public Recorder(int limit) {
        this.limit = limit <= 0 ? DEFAULT_LIMIT : limit;
    }

    @Override
    public synchronized void export(FinishedSpan span) {
        if (spans.size() >= limit) {
            spans.removeFirst(); // descarta el más antiguo
        }
        spans.addLast(span);
    }

    /** Una copia de los spans guardados, del más antiguo al más nuevo. */
    public synchronized List<FinishedSpan> spans() {
        return List.copyOf(spans);
    }

    public List<FinishedSpan> named(String name) {
        return spans().stream().filter(s -> s.name().equals(name)).toList();
    }

    public synchronized void reset() {
        spans.clear();
    }
}
