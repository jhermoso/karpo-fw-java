package io.github.jhermoso.karpo.fw.metrics.vanilla;

import com.sun.net.httpserver.HttpHandler;
import io.github.jhermoso.karpo.fw.internal.GoFloat;
import io.github.jhermoso.karpo.fw.internal.GoText;
import io.github.jhermoso.karpo.fw.metrics.Counter;
import io.github.jhermoso.karpo.fw.metrics.Histogram;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.function.DoubleSupplier;

/**
 * Un medidor sin dependencias que guarda las series en memoria y las escribe en el formato de texto
 * de Prometheus.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos. Un cerrojo protege el mapa de familias y
 * cada familia tiene el suyo para sus series: las sumas son exactas. Los indicadores se leen sin
 * ningún cerrojo cogido.
 */
public final class Registry implements Meter {

    /** Los cubos de un histograma que no pide los suyos, en segundos. */
    public static final List<Double> DEFAULT_BUCKETS =
            List.of(0.001, 0.0025, 0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0);

    /** El orden de las cadenas de Go: byte a byte sobre UTF-8. */
    private static final Comparator<String> GO_ORDER =
            (a, b) -> Arrays.compareUnsigned(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));

    /** Separa las etiquetas en la clave de una serie: el byte 0xFF de Go, que no aparece en UTF-8. */
    private static final Comparator<List<String>> SERIES_ORDER = (a, b) -> Arrays.compareUnsigned(key(a), key(b));

    private enum Kind {
        COUNTER,
        HISTOGRAM,
        GAUGE
    }

    private static final class Series {
        final List<String> labels;
        double value;
        long[] counts;
        double sum;
        long count;
        DoubleSupplier read;
        Object owner;

        Series(List<String> labels) {
            this.labels = labels;
        }
    }

    /** Una métrica con sus series. Las series y sus valores se tocan con el cerrojo de la familia. */
    private static final class Family {
        final String name;
        final String unit;
        final String help;
        final Kind kind;
        final double[] buckets;
        final TreeMap<List<String>, Series> series = new TreeMap<>(SERIES_ORDER);

        Family(String name, String unit, String help, Kind kind, double[] buckets) {
            this.name = name;
            this.unit = unit;
            this.help = help;
            this.kind = kind;
            this.buckets = buckets;
        }

        Series at(String[] labels) {
            return series.computeIfAbsent(pairs(labels), l -> {
                Series s = new Series(l);
                if (kind == Kind.HISTOGRAM) {
                    s.counts = new long[buckets.length + 1];
                }
                return s;
            });
        }

        Series find(String[] labels) {
            return series.get(pairs(labels));
        }
    }

    private final TreeMap<String, Family> families = new TreeMap<>(GO_ORDER);

    public Registry() {
    }

    /** Las etiquetas en pares; una última sin pareja se descarta. */
    private static List<String> pairs(String[] labels) {
        return List.of(labels).subList(0, labels.length & ~1);
    }

    private static byte[] key(List<String> labels) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < labels.size(); i++) {
            if (i > 0) {
                out.write(0xFF);
            }
            out.writeBytes(labels.get(i).getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    private Family family(String name, String unit, String help, Kind kind, double[] buckets) {
        synchronized (families) {
            Family f = families.get(name);
            if (f != null) {
                if (f.kind != kind) {
                    throw new IllegalStateException(
                            "metrics: " + GoText.quote(name) + " is already registered as another kind of instrument");
                }
                return f;
            }
            double[] sorted = null;
            if (kind == Kind.HISTOGRAM) {
                sorted = buckets.length == 0
                        ? DEFAULT_BUCKETS.stream().mapToDouble(Double::doubleValue).toArray()
                        : buckets.clone();
                Arrays.sort(sorted);
            }
            f = new Family(name, unit, help, kind, sorted);
            families.put(name, f);
            return f;
        }
    }

    /** El mismo nombre da el mismo contador; si el nombre es de otro tipo de instrumento, lanza. */
    @Override
    public Counter counter(String name, String unit, String help) {
        Family f = family(name, unit, help, Kind.COUNTER, null);
        return (ctx, n, labels) -> {
            if (n < 0 || Double.isNaN(n)) {
                return;
            }
            synchronized (f) {
                f.at(labels).value += n;
            }
        };
    }

    /** Los cubos se copian y se ordenan; los de una segunda petición del mismo nombre se ignoran. */
    @Override
    public Histogram histogram(String name, String unit, String help, double... buckets) {
        Family f = family(name, unit, help, Kind.HISTOGRAM, buckets);
        return (ctx, v, labels) -> {
            if (Double.isNaN(v)) {
                return;
            }
            synchronized (f) {
                Series s = f.at(labels);
                int i = 0;
                while (i < f.buckets.length && f.buckets[i] < v) { // primer límite >= v
                    i++;
                }
                s.counts[i]++;
                s.sum += v;
                s.count++;
            }
        };
    }

    /** Registrar otra vez las mismas etiquetas sustituye la lectura; la baja del anterior ya no quita nada. */
    @Override
    public Registration gauge(String name, String unit, String help, DoubleSupplier read, String... labels) {
        Family f = family(name, unit, help, Kind.GAUGE, null);
        Object owner = new Object();
        List<String> key;
        synchronized (f) {
            Series s = f.at(labels);
            s.read = read;
            s.owner = owner;
            key = s.labels;
        }
        return () -> {
            synchronized (f) {
                Series current = f.series.get(key);
                if (current != null && current.owner == owner) {
                    f.series.remove(key);
                }
            }
        };
    }

    private Family lookup(String name, Kind kind) {
        synchronized (families) {
            Family f = families.get(name);
            return f != null && f.kind == kind ? f : null;
        }
    }

    /** El valor de una serie de un contador; 0 si no existe. */
    public double counterValue(String name, String... labels) {
        Family f = lookup(name, Kind.COUNTER);
        if (f == null) {
            return 0;
        }
        synchronized (f) {
            Series s = f.find(labels);
            return s == null ? 0 : s.value;
        }
    }

    /** Cuántas observaciones tiene una serie de un histograma; 0 si no existe. */
    public long histogramCount(String name, String... labels) {
        Family f = lookup(name, Kind.HISTOGRAM);
        if (f == null) {
            return 0;
        }
        synchronized (f) {
            Series s = f.find(labels);
            return s == null ? 0 : s.count;
        }
    }

    /** Cuántas observaciones tiene un histograma entre todas sus series. */
    public long histogramTotal(String name) {
        Family f = lookup(name, Kind.HISTOGRAM);
        if (f == null) {
            return 0;
        }
        synchronized (f) {
            long n = 0;
            for (Series s : f.series.values()) {
                n += s.count;
            }
            return n;
        }
    }

    /** Lo que lee ahora un indicador; vacío si no existe. */
    public OptionalDouble gaugeValue(String name, String... labels) {
        Family f = lookup(name, Kind.GAUGE);
        if (f == null) {
            return OptionalDouble.empty();
        }
        DoubleSupplier read;
        synchronized (f) {
            Series s = f.find(labels);
            read = s == null ? null : s.read;
        }
        return read == null ? OptionalDouble.empty() : OptionalDouble.of(read.getAsDouble());
    }

    /** Las etiquetas de cada serie de una métrica, en orden. */
    public List<List<String>> seriesLabels(String name) {
        Family f;
        synchronized (families) {
            f = families.get(name);
        }
        if (f == null) {
            return List.of();
        }
        synchronized (f) {
            return List.copyOf(f.series.keySet());
        }
    }

    /** Sirve {@link #writeText} por HTTP. */
    public HttpHandler handler() {
        return exchange -> {
            StringBuilder text = new StringBuilder();
            writeText(text);
            byte[] body = text.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length == 0 ? -1 : body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        };
    }

    private record GaugeRead(List<String> labels, DoubleSupplier read) {
    }

    /**
     * Escribe todas las métricas en el formato de texto de Prometheus, por orden de nombre.
     *
     * @throws IOException si falla el destino
     */
    public void writeText(Appendable out) throws IOException {
        List<Family> snapshot;
        synchronized (families) {
            snapshot = List.copyOf(families.values());
        }
        StringBuilder sb = new StringBuilder();
        for (Family f : snapshot) {
            String pname = promName(f.name, f.unit);
            String type;
            StringBuilder body = new StringBuilder();
            List<GaugeRead> gauges = new ArrayList<>();
            synchronized (f) {
                switch (f.kind) {
                    case COUNTER -> {
                        pname += "_total";
                        type = "counter";
                        for (Series s : f.series.values()) {
                            body.append(pname).append(promLabels(s.labels)).append(' ').append(GoFloat.format(s.value))
                                    .append('\n');
                        }
                    }
                    case HISTOGRAM -> {
                        type = "histogram";
                        for (Series s : f.series.values()) {
                            long cumulative = 0;
                            for (int i = 0; i < f.buckets.length; i++) {
                                cumulative += s.counts[i];
                                body.append(pname).append("_bucket")
                                        .append(promLabels(s.labels, "le", GoFloat.format(f.buckets[i]))).append(' ')
                                        .append(cumulative).append('\n');
                            }
                            body.append(pname).append("_bucket").append(promLabels(s.labels, "le", "+Inf")).append(' ')
                                    .append(s.count).append('\n');
                            body.append(pname).append("_sum").append(promLabels(s.labels)).append(' ')
                                    .append(GoFloat.format(s.sum)).append('\n');
                            body.append(pname).append("_count").append(promLabels(s.labels)).append(' ').append(s.count)
                                    .append('\n');
                        }
                    }
                    default -> {
                        type = "gauge";
                        for (Series s : f.series.values()) {
                            gauges.add(new GaugeRead(s.labels, s.read));
                        }
                    }
                }
            }
            for (GaugeRead g : gauges) { // fuera del cerrojo: la lectura es código de otro
                body.append(pname).append(promLabels(g.labels)).append(' ').append(GoFloat.format(g.read.getAsDouble()))
                        .append('\n');
            }
            if (body.isEmpty()) {
                continue;
            }
            if (!f.help.isEmpty()) {
                sb.append("# HELP ").append(pname).append(' ').append(f.help.replace("\\", "\\\\").replace("\n", "\\n"))
                        .append('\n');
            }
            sb.append("# TYPE ").append(pname).append(' ').append(type).append('\n').append(body);
        }
        out.append(sb);
    }

    private static String promName(String name, String unit) {
        String n = sanitize(name);
        return switch (unit) {
            case Metrics.UNIT_SECONDS -> n + "_seconds";
            case "By" -> n + "_bytes";
            default -> n;
        };
    }

    /** Lo que no vale en un nombre de Prometheus pasa a {@code _}, byte a byte como en Go. */
    private static String sanitize(String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < b.length; i++) {
            byte c = b[i];
            boolean ok = c == '_' || c == ':' || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (i > 0 && c >= '0' && c <= '9');
            if (!ok) {
                b[i] = '_';
            }
        }
        return new String(b, StandardCharsets.US_ASCII);
    }

    private static String promLabels(List<String> pairs, String... extra) {
        List<String> all = new ArrayList<>(pairs);
        all.addAll(List.of(extra));
        if (all.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i + 1 < all.size(); i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(sanitize(all.get(i)).replace(':', '_')).append("=\"")
                    .append(all.get(i + 1).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")).append('"');
        }
        return sb.append('}').toString();
    }

    /** Registra en {@code meter} tres indicadores de la JVM: hilos vivos, memoria del montón y ciclos de recolección. */
    public static void registerRuntime(Meter meter) {
        meter.gauge("jvm.threads", Metrics.UNIT_NONE, "Live threads.",
                () -> ManagementFactory.getThreadMXBean().getThreadCount());
        meter.gauge("jvm.memory.heap", "By", "Bytes of heap memory in use.",
                () -> ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
        meter.gauge("jvm.gc.cycles", Metrics.UNIT_NONE, "Completed garbage collection cycles.",
                () -> gcCycles(ManagementFactory.getGarbageCollectorMXBeans().stream()
                        .mapToLong(GarbageCollectorMXBean::getCollectionCount).toArray()));
    }

    /** La suma de los recuentos de cada recolector; uno negativo significa «no disponible» y no cuenta. */
    static double gcCycles(long[] counts) {
        long total = 0;
        for (long c : counts) {
            if (c > 0) {
                total += c;
            }
        }
        return total;
    }
}
