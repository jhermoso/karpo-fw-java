package io.github.jhermoso.karpo.fw.application.approval;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.Target;
import java.util.Objects;
import java.util.Optional;

/**
 * Lo que se pide.
 *
 * @param group agrupa las acciones que no pueden estar pendientes a la vez sobre el mismo objetivo;
 *     vacío, la propia acción
 */
public record RequestInput(UUID company, Action action, Target target, Optional<RawJson> payload,
        Optional<String> reason, Optional<String> group) {

    public RequestInput {
        Objects.requireNonNull(company, "company");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(group, "group");
    }
}
