package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.metrics.Counter;
import io.github.jhermoso.karpo.fw.metrics.Histogram;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleSupplier;

/** Un medidor que apunta cada valor que recibe, con su nombre y sus etiquetas. Seguro entre hilos. */
public final class CapturingMeter implements Meter {

    /** Una observación: nombre del instrumento, valor y etiquetas. */
    public record Observation(String name, double value, List<String> labels) {
    }

    private final List<Observation> observations = new CopyOnWriteArrayList<>();

    public List<Observation> observations() {
        return List.copyOf(observations);
    }

    public List<Observation> named(String name) {
        return observations.stream().filter(o -> o.name().equals(name)).toList();
    }

    @Override
    public Counter counter(String name, String unit, String help) {
        return (ctx, n, labels) -> observations.add(new Observation(name, n, List.of(labels)));
    }

    @Override
    public Histogram histogram(String name, String unit, String help, double... buckets) {
        return (ctx, v, labels) -> observations.add(new Observation(name, v, List.of(labels)));
    }

    @Override
    public Registration gauge(String name, String unit, String help, DoubleSupplier read, String... labels) {
        return () -> {
        };
    }
}
