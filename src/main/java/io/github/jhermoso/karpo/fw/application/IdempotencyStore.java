package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Duration;
import java.util.Optional;

/** Donde se guarda el resultado de una petición idempotente. Debe admitir llamadas desde varios hilos. */
public interface IdempotencyStore {

    Optional<RawJson> get(Context ctx, String key);

    void put(Context ctx, String key, RawJson value, Duration ttl);
}
