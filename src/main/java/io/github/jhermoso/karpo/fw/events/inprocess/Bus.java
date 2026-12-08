package io.github.jhermoso.karpo.fw.events.inprocess;

import io.github.jhermoso.karpo.fw.application.Dispatcher;
import io.github.jhermoso.karpo.fw.application.EventHandler;
import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.internal.Failures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Un despachador síncrono en memoria: {@link #publish} llama a los manejadores uno tras otro, en el
 * hilo que publica; primero los del tipo del evento y después los del comodín.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos. Se publica sobre una copia de los
 * suscriptores y sin cerrojo, así que un manejador puede suscribir o dar de baja; una baja
 * simultánea a una publicación puede recibir aún ese evento.
 */
public final class Bus implements Dispatcher {

    private record Entry(long id, EventHandler handler) {
    }

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, List<Entry>> subscribers = new HashMap<>();
    private long counter;

    @Override
    public Subscription subscribe(String eventType, EventHandler handler) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(handler, "handler");
        long id;
        lock.writeLock().lock();
        try {
            id = ++counter;
            subscribers.computeIfAbsent(eventType, k -> new ArrayList<>()).add(new Entry(id, handler));
        } finally {
            lock.writeLock().unlock();
        }
        return () -> {
            lock.writeLock().lock();
            try {
                List<Entry> entries = subscribers.get(eventType);
                entries.removeIf(e -> e.id() == id);
            } finally {
                lock.writeLock().unlock();
            }
        };
    }

    /**
     * Llama a cada manejador. Antes de cada uno mira el contexto: si ha terminado, lanza su fallo y
     * no sigue (los fallos de los manejadores anteriores se descartan). Si no, al acabar lanza el
     * primer fallo de un manejador, con los demás como suprimidos.
     */
    @Override
    public void publish(Context ctx, Event evt) {
        Objects.requireNonNull(evt, "evt");
        List<Entry> targets = new ArrayList<>();
        lock.readLock().lock();
        try {
            targets.addAll(subscribers.getOrDefault(evt.eventType(), List.of()));
            targets.addAll(subscribers.getOrDefault(WILDCARD_EVENT_TYPE, List.of()));
        } finally {
            lock.readLock().unlock();
        }
        List<RuntimeException> failures = new ArrayList<>();
        for (Entry target : targets) {
            ctx.throwIfDone();
            try {
                target.handler().handle(ctx, evt);
            } catch (RuntimeException e) {
                failures.add(e);
            }
        }
        Failures.throwFirst(failures);
    }
}
