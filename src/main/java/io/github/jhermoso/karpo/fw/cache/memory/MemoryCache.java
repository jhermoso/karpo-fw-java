package io.github.jhermoso.karpo.fw.cache.memory;

import io.github.jhermoso.karpo.fw.cache.Cache;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.time.Clock;
import io.github.jhermoso.karpo.fw.time.real.RealClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caché en memoria ({@code memory.MemoryCache} de Go). No mira el contexto.
 *
 * <p><strong>Concurrencia:</strong> segura entre hilos. Las entradas son inmutables y viven en un
 * {@link ConcurrentHashMap}; la hora se pregunta sin ningún cerrojo cogido. Una lectura que
 * encuentra una entrada caducada la borra sólo si sigue siendo esa misma entrada, así que un
 * {@code set} simultáneo nunca se pierde. No se garantiza el orden entre dos {@code set}
 * simultáneos de la misma clave.
 *
 * @param <K> el tipo de la clave
 * @param <V> el tipo del valor
 */
public final class MemoryCache<K, V> implements Cache<K, V> {

    /** Una entrada: identidad propia, para el borrado condicional. */
    private static final class Entry<V> {

        final V value;
        final Instant expiresAt; // null: no caduca

        Entry(V value, Instant expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }
    }

    private final ConcurrentHashMap<K, Entry<V>> items = new ConcurrentHashMap<>();
    private final Clock clock;

    /** Crea la caché con el reloj del sistema. */
    public MemoryCache() {
        this(new RealClock());
    }

    /** Crea la caché con el reloj dado. */
    public MemoryCache(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Optional<V> get(Context ctx, K key) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(key, "key");
        Entry<V> entry = items.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt != null && clock.now().isAfter(entry.expiresAt)) {
            items.remove(key, entry); // sólo si sigue siendo la misma entrada
            return Optional.empty();
        }
        return Optional.of(entry.value);
    }

    @Override
    public void set(Context ctx, K key, V value, Duration ttl) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(ttl, "ttl");
        Instant expiresAt = ttl.isPositive() ? clock.now().plus(ttl) : null;
        items.put(key, new Entry<>(value, expiresAt));
    }

    @Override
    public void delete(Context ctx, K key) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(key, "key");
        items.remove(key);
    }

    @Override
    public void clear(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        items.clear();
    }
}
