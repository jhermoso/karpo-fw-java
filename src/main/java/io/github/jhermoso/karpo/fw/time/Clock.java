package io.github.jhermoso.karpo.fw.time;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

/**
 * El reloj del framework ({@code time.Clock} de Go): la hora, el tiempo transcurrido y la espera.
 * Es además un {@link InstantSource}, así que sirve donde el dominio pide uno ({@code
 * DomainClock.set}).
 *
 * <p><strong>Concurrencia:</strong> las implementaciones deben admitir uso desde varios hilos.
 */
public interface Clock extends InstantSource {

    /** La hora actual. */
    Instant now();

    /** El tiempo transcurrido desde {@code t} hasta la hora actual. */
    Duration since(Instant t);

    /** Espera {@code d}. Un reloj de prueba avanza su hora en vez de esperar. */
    void sleep(Duration d);

    /** La hora actual, para quien lo usa como {@link InstantSource}. */
    @Override
    default Instant instant() {
        return now();
    }
}
