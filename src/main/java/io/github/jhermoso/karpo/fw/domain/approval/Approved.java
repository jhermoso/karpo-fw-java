package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Objects;
import java.util.Optional;

/**
 * La solicitud se ha aprobado; el contexto dueño de la acción debe aplicarla.
 *
 * @param meta metadatos del evento
 * @param company empresa
 * @param action acción pedida
 * @param target objetivo
 * @param payload lo pedido, en JSON
 * @param requestedBy party del solicitante
 * @param resolvedBy party de quien resolvió
 * @param comment comentario de la resolución
 */
public record Approved(EventMeta meta, UUID company, Action action, Target target, Optional<RawJson> payload,
        UUID requestedBy, UUID resolvedBy, Optional<String> comment) implements Resolution {

    /** El nombre estable del evento. */
    public static final String TYPE = "approval.approved";

    /** Rechaza {@code null}. */
    public Approved {
        Objects.requireNonNull(meta, "meta");
        Objects.requireNonNull(company, "company");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(requestedBy, "requestedBy");
        Objects.requireNonNull(resolvedBy, "resolvedBy");
        Objects.requireNonNull(comment, "comment");
    }

    @Override
    public String eventType() {
        return TYPE;
    }
}
