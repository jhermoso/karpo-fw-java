package io.github.jhermoso.karpo.fw.time.real;

import io.github.jhermoso.karpo.fw.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * El reloj del sistema ({@code real.RealClock} de Go).
 *
 * <p><strong>Concurrencia:</strong> sin estado; seguro entre hilos.
 */
public final class RealClock implements Clock {

    /** Crea el reloj. */
    public RealClock() {
    }

    @Override
    public Instant now() {
        return Instant.now();
    }

    @Override
    public Duration since(Instant t) {
        Objects.requireNonNull(t, "t");
        return Duration.between(t, Instant.now());
    }

    /**
     * Duerme el hilo {@code d}. Si lo interrumpen, restaura la marca de interrupción y vuelve antes
     * de tiempo: {@code time.Sleep} de Go no se puede interrumpir y una excepción comprobada aquí
     * contaminaría a todos los usuarios del reloj.
     */
    @Override
    public void sleep(Duration d) {
        Objects.requireNonNull(d, "d");
        if (d.isNegative()) {
            return;
        }
        try {
            Thread.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
