package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.time.Instant;
import java.util.Optional;

/** El libro de claves de idempotencia de la API. Debe admitir llamadas desde varios hilos. */
public interface IdempotencyLedger {

    Optional<IdempotencyEntry> find(Context ctx, String tenant, UUID subject, String key);

    /** Reserva la clave; si ya está reservada, lanza una {@code ConflictException}. */
    void reserve(Context ctx, IdempotencyEntry entry);

    void remove(Context ctx, String tenant, UUID subject, String key);

    /** Borra las reservas caducadas antes de {@code before} y dice cuántas. */
    long purge(Context ctx, Instant before);
}
