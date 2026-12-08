package io.github.jhermoso.karpo.fw.application.outbox;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.EventRecorder;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.json.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * El {@link EventRecorder} que codifica los eventos en JSON y los añade a un {@link OutboxStore}
 * en la unidad de trabajo en curso.
 *
 * <p><strong>Concurrencia:</strong> sin estado propio; tan seguro como el almacén.
 */
public final class Recorder implements EventRecorder {

    private final OutboxStore store;

    public Recorder(OutboxStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    /**
     * @throws io.github.jhermoso.karpo.fw.json.JsonCodecException si un evento no tiene forma JSON
     */
    @Override
    public void record(Context ctx, List<Event> events) {
        Objects.requireNonNull(ctx, "ctx");
        List<OutboxMessage> msgs = new ArrayList<>(events.size());
        Optional<String> correlation = Contexts.correlationId(ctx);
        Optional<String> causation = Contexts.causationId(ctx);
        for (Event evt : events) {
            EventMeta m = evt.meta();
            String id = m.eventId().isEmpty() ? UUID.generate().toString() : m.eventId();
            msgs.add(new OutboxMessage(id, evt.eventType(), m.aggregateType(), m.aggregateId(),
                    m.aggregateVersion(), Json.encode(evt), m.occurredAt(), correlation, causation, 0,
                    Optional.empty()));
        }
        store.append(ctx, msgs);
    }
}
