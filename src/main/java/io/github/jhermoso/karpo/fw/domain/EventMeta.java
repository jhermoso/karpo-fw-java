package io.github.jhermoso.karpo.fw.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/** El sobre de metadatos que comparten todos los eventos de dominio. */
public record EventMeta(String eventId, Instant occurredAt, Optional<String> aggregateType,
                        Optional<String> aggregateId, OptionalLong aggregateVersion) {

    public EventMeta {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(aggregateType, "aggregateType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(aggregateVersion, "aggregateVersion");
    }

    /**
     * Metadatos con un id nuevo y la hora actual del dominio, sin agregado. Dentro de un agregado
     * es preferible {@code BaseAggregateRoot.newEventMeta()}, que rellena además sus campos.
     */
    public static EventMeta create() {
        return new EventMeta(UUID.generate().toString(), DomainClock.now(), Optional.empty(), Optional.empty(),
            OptionalLong.empty());
    }

    /** Metadatos con un id nuevo, la hora actual del dominio y el agregado de origen. */
    public static EventMeta forAggregate(String type, String id, long version) {
        return new EventMeta(UUID.generate().toString(), DomainClock.now(), Optional.of(type), Optional.of(id),
            OptionalLong.of(version));
    }
}
