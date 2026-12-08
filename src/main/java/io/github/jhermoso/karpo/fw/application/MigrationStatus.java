package io.github.jhermoso.karpo.fw.application;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * El estado de una migración.
 *
 * @param context el contexto delimitado al que pertenece
 * @param version su número
 * @param name su nombre
 * @param state su estado
 * @param appliedAt cuándo se aplicó
 */
public record MigrationStatus(String context, long version, String name, MigrationState state,
        Optional<Instant> appliedAt) {

    public MigrationStatus {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(appliedAt, "appliedAt");
    }
}
