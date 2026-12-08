package io.github.jhermoso.karpo.fw.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Un apunte del rastro de auditoría: quién hizo qué a un agregado.
 *
 * @param id el id del apunte
 * @param aggregateType el tipo del agregado
 * @param aggregateId su id
 * @param aggregateVersion su versión tras la operación
 * @param operation qué se hizo
 * @param actor quién
 * @param channel por qué canal
 * @param importProvenance de qué importación viene (clave {@code import})
 * @param correlationId la correlación de la operación
 * @param at cuándo
 * @param changes los campos que cambiaron
 * @param events los tipos de los eventos que emitió
 */
public record AuditRecord(String id, String aggregateType, String aggregateId, long aggregateVersion,
        AuditOperation operation, Actor actor, Optional<Channel> channel,
        @JsonProperty("import") Optional<ImportProvenance> importProvenance, Optional<String> correlationId, Instant at,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldChange> changes,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> events) {

    public AuditRecord {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(aggregateType, "aggregateType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(importProvenance, "importProvenance");
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(at, "at");
        changes = List.copyOf(changes);
        events = List.copyOf(events);
    }
}
