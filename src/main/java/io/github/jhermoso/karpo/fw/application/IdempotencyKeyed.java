package io.github.jhermoso.karpo.fw.application;

import java.util.Optional;

/** Una petición que puede traer clave de idempotencia. */
@FunctionalInterface
public interface IdempotencyKeyed {

    Optional<String> idempotencyKey();
}
