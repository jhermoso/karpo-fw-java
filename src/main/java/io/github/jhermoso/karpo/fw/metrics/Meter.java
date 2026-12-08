package io.github.jhermoso.karpo.fw.metrics;

import java.util.function.DoubleSupplier;

/**
 * De dónde salen los instrumentos. <strong>Concurrencia:</strong> una implementación debe admitir
 * llamadas desde varios hilos.
 */
public interface Meter {

    Counter counter(String name, String unit, String help);

    /** @param buckets los límites superiores de los cubos; sin ninguno, los de la implementación */
    Histogram histogram(String name, String unit, String help, double... buckets);

    /**
     * Un indicador: un valor que se lee cuando se pide.
     *
     * @return con qué darlo de baja
     */
    Registration gauge(String name, String unit, String help, DoubleSupplier read, String... labels);

    /** Un medidor que no mide nada. */
    static Meter noop() {
        return Noop.INSTANCE;
    }

    /** La baja de un indicador. */
    @FunctionalInterface
    interface Registration {

        void unregister();
    }
}
