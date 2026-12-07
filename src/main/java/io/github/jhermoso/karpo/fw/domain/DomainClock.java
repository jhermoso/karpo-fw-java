package io.github.jhermoso.karpo.fw.domain;

import java.time.Instant;
import java.time.InstantSource;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * El reloj del dominio. Los agregados lo usan para fechar los eventos de dominio, y toda
 * comprobación de «ahora» pasa por él, de modo que las pruebas pueden hacer el tiempo determinista.
 */
public final class DomainClock {

    private static final AtomicReference<InstantSource> SOURCE = new AtomicReference<>(InstantSource.system());

    private DomainClock() {
    }

    /** El instante actual según el reloj del dominio. */
    public static Instant now() {
        return SOURCE.get().instant();
    }

    /**
     * Sustituye el reloj del dominio y devuelve con qué restaurar el anterior. Pensado para las
     * raíces de composición y las pruebas (con {@code try}-con-recursos). Para volver al reloj del
     * sistema: {@code set(InstantSource.system())}.
     */
    public static Restore set(InstantSource source) {
        InstantSource previous = SOURCE.getAndSet(Objects.requireNonNull(source, "source"));
        return () -> SOURCE.set(previous);
    }

    /** Restaura el reloj que había antes de {@link DomainClock#set}. */
    @FunctionalInterface
    public interface Restore extends AutoCloseable {

        @Override
        void close();
    }
}
