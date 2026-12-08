package io.github.jhermoso.karpo.fw.metrics;

import java.util.function.DoubleSupplier;

/** El medidor que no mide nada. */
enum Noop implements Meter {
    INSTANCE;

    @Override
    public Counter counter(String name, String unit, String help) {
        return (ctx, n, labels) -> {
        };
    }

    @Override
    public Histogram histogram(String name, String unit, String help, double... buckets) {
        return (ctx, v, labels) -> {
        };
    }

    @Override
    public Registration gauge(String name, String unit, String help, DoubleSupplier read, String... labels) {
        return () -> {
        };
    }
}
