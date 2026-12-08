package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.UUID;
import java.time.Instant;
import java.util.Objects;

/**
 * Una reserva de clave de idempotencia.
 *
 * @param tenant el inquilino
 * @param subject quién hizo la petición
 * @param key la clave
 * @param requestHash la huella de la petición
 * @param resourceId el recurso que creó
 * @param status el estado HTTP con que se respondió
 * @param createdAt cuándo se reservó
 * @param expiresAt cuándo caduca
 */
public record IdempotencyEntry(String tenant, UUID subject, String key, String requestHash, UUID resourceId, int status,
        Instant createdAt, Instant expiresAt) {

    public IdempotencyEntry {
        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(requestHash, "requestHash");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
