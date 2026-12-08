package io.github.jhermoso.karpo.fw.cache;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.time.Duration;
import java.util.Optional;

/**
 * Caché de clave y valor con caducidad opcional ({@code cache.Cache} de Go).
 *
 * <p><strong>Concurrencia:</strong> las implementaciones deben admitir uso desde varios hilos.
 *
 * @param <K> el tipo de la clave
 * @param <V> el tipo del valor
 */
public interface Cache<K, V> {

    /** El valor guardado bajo {@code key}, si existe y no ha caducado. */
    Optional<V> get(Context ctx, K key);

    /** Guarda {@code value} bajo {@code key}. Con {@code ttl <= 0} no caduca. */
    void set(Context ctx, K key, V value, Duration ttl);

    /** Quita la entrada de {@code key}, si existe. */
    void delete(Context ctx, K key);

    /** Vacía la caché. */
    void clear(Context ctx);
}
