package io.github.jhermoso.karpo.fw.application.messaging;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.EventRecorder;
import io.github.jhermoso.karpo.fw.application.IntegrationEvent;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.application.Translator;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import io.github.jhermoso.karpo.fw.json.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;

/**
 * El {@link EventRecorder} del outbox de integración: pasa cada evento de dominio por los
 * traductores (primero los de su tipo, después los generales) y añade al almacén los eventos de
 * integración resultantes. Se combina con el del outbox de dominio con
 * {@link io.github.jhermoso.karpo.fw.application.outbox.Recorders#of}.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; se puede registrar mientras se usa. Los
 * traductores y el almacén se llaman sin cerrojo.
 */
public final class Recorder implements EventRecorder {

    private final String source;
    private final OutboxStore store;
    private final ConcurrentHashMap<String, List<Translator>> byType = new ConcurrentHashMap<>();
    private final List<Translator> translators = new CopyOnWriteArrayList<>();

    public Recorder(String source, OutboxStore store) {
        this.source = Objects.requireNonNull(source, "source");
        this.store = Objects.requireNonNull(store, "store");
    }

    /** El contexto delimitado que publica. */
    public String source() {
        return source;
    }

    /** Registra un traductor que ve todos los eventos de dominio. */
    public Recorder use(Translator t) {
        translators.add(Objects.requireNonNull(t, "t"));
        return this;
    }

    /**
     * Registra una traducción tipada para los eventos de dominio de nombre {@code eventType}.
     *
     * @throws IllegalStateException al registrar, si con ese nombre llega un evento de otra clase
     */
    public <E extends Event> Recorder on(String eventType, Class<E> eventClass,
            BiFunction<Context, E, List<IntegrationEvent>> fn) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(eventClass, "eventClass");
        Objects.requireNonNull(fn, "fn");
        byType.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>()).add((ctx, evt) -> {
            if (!eventClass.isInstance(evt)) {
                throw new IllegalStateException(
                        "messaging: translator for " + eventType + " received " + evt.getClass().getName());
            }
            return fn.apply(ctx, eventClass.cast(evt));
        });
        return this;
    }

    @Override
    public void record(Context ctx, List<Event> events) {
        Objects.requireNonNull(ctx, "ctx");
        List<OutboxMessage> msgs = new ArrayList<>();
        for (Event evt : events) {
            List<Translator> ts = new ArrayList<>(byType.getOrDefault(evt.eventType(), List.of()));
            ts.addAll(translators);
            for (Translator t : ts) {
                for (IntegrationEvent ie : t.translate(ctx, evt)) {
                    msgs.add(message(ctx, evt, ie));
                }
            }
        }
        if (!msgs.isEmpty()) {
            store.append(ctx, msgs);
        }
    }

    private static OutboxMessage message(Context ctx, Event evt, IntegrationEvent ie) {
        String t = ie.integrationEventType();
        if (!Messaging.validType(t)) {
            throw new ValidationException("integration event type " + GoText.quote(t)
                    + " must be {context}.{fact}.v{n}");
        }
        EventMeta meta = evt.meta();
        return new OutboxMessage(UUID.generate().toString(), t, meta.aggregateType(), meta.aggregateId(),
                meta.aggregateVersion(), Json.encode(ie), meta.occurredAt(), Contexts.correlationId(ctx),
                Optional.of(meta.eventId()).filter(s -> !s.isEmpty()), 0, Optional.empty());
    }
}
