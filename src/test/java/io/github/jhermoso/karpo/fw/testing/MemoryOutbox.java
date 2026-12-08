package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Un outbox en memoria. Seguro entre hilos; lo añadido dentro de una unidad que falla se deshace. */
public final class MemoryOutbox implements OutboxStore {

    private final MemoryStore store;
    private final Object lock = new Object();
    private final Map<String, OutboxMessage> rows = new HashMap<>();
    private final Set<String> processed = new HashSet<>();

    public MemoryOutbox(MemoryStore store) {
        this.store = store;
    }

    @Override
    public void append(Context ctx, List<OutboxMessage> messages) {
        List<OutboxMessage> added = List.copyOf(messages);
        synchronized (lock) {
            added.forEach(m -> rows.put(m.id(), m));
        }
        store.onRollback(ctx, () -> {
            synchronized (lock) {
                added.forEach(m -> rows.remove(m.id()));
            }
        });
    }

    @Override
    public List<OutboxMessage> pending(Context ctx, int limit, int maxAttempts) {
        List<OutboxMessage> out = new ArrayList<>();
        synchronized (lock) {
            for (OutboxMessage m : rows.values()) {
                if (!processed.contains(m.id()) && m.attempts() < maxAttempts) {
                    out.add(m);
                }
            }
        }
        out.sort(Comparator.comparing(OutboxMessage::occurredAt).thenComparing(OutboxMessage::id));
        return limit > 0 && out.size() > limit ? List.copyOf(out.subList(0, limit)) : out;
    }

    @Override
    public void markProcessed(Context ctx, String id) {
        synchronized (lock) {
            if (rows.containsKey(id)) {
                processed.add(id);
            }
        }
    }

    @Override
    public void markFailed(Context ctx, String id, Throwable cause) {
        synchronized (lock) {
            rows.computeIfPresent(id, (k, m) -> new OutboxMessage(m.id(), m.eventType(), m.aggregateType(),
                    m.aggregateId(), m.aggregateVersion(), m.payload(), m.occurredAt(), m.correlationId(),
                    m.causationId(), m.attempts() + 1,
                    cause == null ? m.lastError() : Optional.of(String.valueOf(cause.getMessage()))));
        }
    }

    /** Todos los mensajes, entregados o no, en el orden de {@link #pending}. */
    public List<OutboxMessage> all() {
        List<OutboxMessage> out;
        synchronized (lock) {
            out = new ArrayList<>(rows.values());
        }
        out.sort(Comparator.comparing(OutboxMessage::occurredAt).thenComparing(OutboxMessage::id));
        return out;
    }

    /** Dice si el mensaje está marcado como entregado. */
    public boolean isProcessed(String id) {
        synchronized (lock) {
            return processed.contains(id);
        }
    }
}
