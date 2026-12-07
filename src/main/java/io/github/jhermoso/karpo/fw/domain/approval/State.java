package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * La foto de una solicitud, para reconstituirla y para persistirla.
 *
 * @param company empresa en la que se pide
 * @param action acción pedida
 * @param target objetivo
 * @param payload lo pedido, en JSON; la acción lo interpreta al aplicarse
 * @param reason motivo del solicitante
 * @param requestedBy party del solicitante
 * @param requestedAt cuándo se pidió
 * @param status estado
 * @param resolvedBy party de quien resolvió (o canceló)
 * @param resolvedAt cuándo se resolvió
 * @param comment comentario de la resolución
 * @param group grupo de acciones que no pueden estar pendientes a la vez sobre el mismo objetivo;
 *     vacío vale la propia acción
 */
public record State(UUID company, Action action, Target target, Optional<RawJson> payload, Optional<String> reason,
                    UUID requestedBy, Instant requestedAt, Status status, Optional<UUID> resolvedBy,
                    Optional<Instant> resolvedAt, Optional<String> comment, Optional<String> group) {

    /** Sólo rechaza {@code null}: reconstituir no valida. */
    public State {
        Objects.requireNonNull(company, "company");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(requestedBy, "requestedBy");
        Objects.requireNonNull(requestedAt, "requestedAt");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(resolvedBy, "resolvedBy");
        Objects.requireNonNull(resolvedAt, "resolvedAt");
        Objects.requireNonNull(comment, "comment");
        Objects.requireNonNull(group, "group");
    }
}
