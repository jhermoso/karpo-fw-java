package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Quién creó y quién modificó por última vez un agregado, y cuándo.
 *
 * @param createdAt el instante de creación
 * @param createdBy quién lo creó
 * @param modifiedAt el instante de la última modificación, si se ha modificado
 * @param modifiedBy quién lo modificó por última vez, si se ha modificado
 */
public record AuditStamp(
        Instant createdAt, Actor createdBy, Optional<Instant> modifiedAt, Optional<Actor> modifiedBy) {

    /** Ningún componente puede ser null. */
    public AuditStamp {
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(createdBy, "createdBy");
        Objects.requireNonNull(modifiedAt, "modifiedAt");
        Objects.requireNonNull(modifiedBy, "modifiedBy");
    }
}
