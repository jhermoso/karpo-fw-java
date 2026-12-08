package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Un evento pendiente de entregar.
 *
 * @param id el id del evento
 * @param eventType su tipo
 * @param aggregateType el tipo del agregado que lo emitió, si lo hay
 * @param aggregateId el id de ese agregado
 * @param aggregateVersion la versión del agregado tras el evento
 * @param payload el evento codificado
 * @param occurredAt cuándo ocurrió
 * @param correlationId la correlación de la operación
 * @param causationId lo que causó la operación
 * @param attempts cuántas entregas han fallado
 * @param lastError el último fallo
 */
public record OutboxMessage(String id, String eventType, Optional<String> aggregateType, Optional<String> aggregateId,
        OptionalLong aggregateVersion, RawJson payload, Instant occurredAt, Optional<String> correlationId,
        Optional<String> causationId, int attempts, Optional<String> lastError) {

    public OutboxMessage {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(aggregateType, "aggregateType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(aggregateVersion, "aggregateVersion");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(causationId, "causationId");
        Objects.requireNonNull(lastError, "lastError");
    }
}
