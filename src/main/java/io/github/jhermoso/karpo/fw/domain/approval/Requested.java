package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Objects;
import java.util.Optional;

/**
 * Se ha pedido una acción que exige aprobación.
 *
 * @param meta metadatos del evento
 * @param company empresa
 * @param action acción pedida
 * @param target objetivo
 * @param payload lo pedido, en JSON
 * @param reason motivo del solicitante
 * @param requestedBy party del solicitante
 */
public record Requested(EventMeta meta, UUID company, Action action, Target target, Optional<RawJson> payload,
                        Optional<String> reason, UUID requestedBy) implements Event {

    /** El nombre estable del evento. */
    public static final String TYPE = "approval.requested";

    /** Rechaza {@code null}. */
    public Requested {
        Objects.requireNonNull(meta, "meta");
        Objects.requireNonNull(company, "company");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(requestedBy, "requestedBy");
    }

    @Override
    public String eventType() {
        return TYPE;
    }
}
