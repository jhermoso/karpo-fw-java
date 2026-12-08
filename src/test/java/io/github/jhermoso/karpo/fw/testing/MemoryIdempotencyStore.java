package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.application.IdempotencyStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Un almacén de idempotencia en memoria, con caducidad según el reloj dado. Seguro entre hilos. */
public final class MemoryIdempotencyStore implements IdempotencyStore {

    private record Item(RawJson value, Optional<Instant> expires) {
    }

    private final InstantSource clock;
    private final Map<String, Item> items = new HashMap<>();

    public MemoryIdempotencyStore(InstantSource clock) {
        this.clock = clock;
    }

    public MemoryIdempotencyStore() {
        this(InstantSource.system());
    }

    @Override
    public synchronized Optional<RawJson> get(Context ctx, String key) {
        Item item = items.get(key);
        if (item == null) {
            return Optional.empty();
        }
        if (item.expires().isPresent() && clock.instant().isAfter(item.expires().get())) {
            items.remove(key);
            return Optional.empty();
        }
        return Optional.of(item.value());
    }

    /** Un plazo de cero o negativo no caduca. */
    @Override
    public synchronized void put(Context ctx, String key, RawJson value, Duration ttl) {
        boolean expires = !ttl.isZero() && !ttl.isNegative();
        items.put(key, new Item(value, expires ? Optional.of(clock.instant().plus(ttl)) : Optional.empty()));
    }

    /** Cuántas claves guarda (caducadas sin leer incluidas). */
    public synchronized int size() {
        return items.size();
    }
}
