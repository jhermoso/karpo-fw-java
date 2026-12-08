package io.github.jhermoso.karpo.fw.messaging.inprocess;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.MessageHandler;
import io.github.jhermoso.karpo.fw.application.MessageSender;
import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.internal.Failures;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Un intermediario síncrono en memoria: {@link #send} entrega cada sobre a cada consumidor suscrito
 * a su tipo, en el hilo que envía. No mira el contexto.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos. Se entrega sobre una copia de las
 * suscripciones y sin cerrojo; una baja simultánea a un envío puede recibir aún ese mensaje.
 */
public final class Broker implements MessageSender {

    private record Entry(String consumer, List<String> types, MessageHandler handler) {
    }

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final List<Entry> subscriptions = new ArrayList<>();

    /**
     * Suscribe al consumidor {@code consumer} a los tipos dados; sin tipos, a todos. La baja quita
     * <strong>todas</strong> las suscripciones de ese nombre de consumidor.
     */
    public Subscription subscribe(String consumer, MessageHandler handler, String... types) {
        Objects.requireNonNull(consumer, "consumer");
        Objects.requireNonNull(handler, "handler");
        Entry entry = new Entry(consumer, List.of(types), handler);
        lock.writeLock().lock();
        try {
            subscriptions.add(entry);
        } finally {
            lock.writeLock().unlock();
        }
        return () -> {
            lock.writeLock().lock();
            try {
                subscriptions.removeIf(e -> e.consumer().equals(consumer));
            } finally {
                lock.writeLock().unlock();
            }
        };
    }

    /**
     * Entrega todos los sobres aunque algún consumidor falle; al acabar lanza el primer fallo, como
     * {@link DeliveryException}, con los demás suprimidos.
     */
    @Override
    public void send(Context ctx, List<Envelope> envelopes) {
        List<Entry> targets;
        lock.readLock().lock();
        try {
            targets = List.copyOf(subscriptions);
        } finally {
            lock.readLock().unlock();
        }
        List<DeliveryException> failures = new ArrayList<>();
        for (Envelope env : envelopes) {
            for (Entry target : targets) {
                if (!target.types().isEmpty() && !target.types().contains(env.type())) {
                    continue;
                }
                try {
                    target.handler().handleMessage(ctx, env);
                } catch (RuntimeException e) {
                    failures.add(new DeliveryException(target.consumer(), env.id().orElse(""), env.type(), e));
                }
            }
        }
        Failures.throwFirst(failures);
    }
}
