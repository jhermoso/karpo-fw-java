package io.github.jhermoso.karpo.fw.application;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * El sobre con que un evento de integración viaja entre contextos.
 *
 * @param id el id único del mensaje: la clave del inbox. En el cable se escribe siempre (vacío si falta)
 * @param type el tipo del evento de integración
 * @param source el contexto que publica
 * @param subject el id del agregado al que se refiere (clave de orden). Se escribe siempre
 * @param occurredAt cuándo ocurrió (clave {@code time})
 * @param correlationId la correlación de la operación
 * @param causationId el id del evento de dominio que lo causó
 * @param data el evento codificado
 */
public record Envelope(@JsonIgnore Optional<String> id, String type, String source,
        @JsonIgnore Optional<String> subject, @JsonProperty("time") Instant occurredAt, Optional<String> correlationId,
        Optional<String> causationId, RawJson data) {

    public Envelope {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(causationId, "causationId");
        Objects.requireNonNull(data, "data");
    }

    @JsonProperty("id")
    private String idText() {
        return id.orElse("");
    }

    @JsonProperty("subject")
    private String subjectText() {
        return subject.orElse("");
    }
}
