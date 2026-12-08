package io.github.jhermoso.karpo.fw.time.fake;

import io.github.jhermoso.karpo.fw.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reloj de prueba: la hora sólo cambia cuando se le dice ({@code fake.FakeClock} de Go).
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; la hora vive en una referencia atómica y
 * cada avance es atómico.
 */
public final class FakeClock implements Clock {

    private final AtomicReference<Instant> current;

    /** Crea el reloj parado en {@code initial}. */
    public FakeClock(Instant initial) {
        this.current = new AtomicReference<>(Objects.requireNonNull(initial, "initial"));
    }

    @Override
    public Instant now() {
        return current.get();
    }

    @Override
    public Duration since(Instant t) {
        Objects.requireNonNull(t, "t");
        return Duration.between(t, current.get());
    }

    /** No espera: avanza la hora {@code d}. */
    @Override
    public void sleep(Duration d) {
        advance(d);
    }

    /** Avanza la hora {@code d}. */
    public void advance(Duration d) {
        Objects.requireNonNull(d, "d");
        current.updateAndGet(now -> now.plus(d));
    }

    /** Pone el reloj en {@code target}. */
    public void set(Instant target) {
        current.set(Objects.requireNonNull(target, "target"));
    }
}
