package io.github.jhermoso.karpo.fw.trace.vanilla;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.SpanContext;
import io.github.jhermoso.karpo.fw.trace.StartConfig;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Un trazador sin dependencias: ids aleatorios, muestreo por proporción y un exportador opcional.
 *
 * <p><strong>Concurrencia:</strong> el trazador es inmutable. Cada span tiene su cerrojo; el
 * exportador se llama fuera de él.
 */
public final class VanillaTracer implements Tracer {

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Las opciones del trazador.
     *
     * @param exporter a quién se entrega cada span muestreado al terminar
     * @param sampleRatio la proporción de trazas nuevas que se muestrean, entre 0 y 1
     * @param clock de dónde sale la hora de inicio y fin
     */
    public record Options(Optional<Exporter> exporter, double sampleRatio, InstantSource clock) {

        /** Sin exportador, todo muestreado, reloj del sistema. */
        public static final Options DEFAULTS = new Options(Optional.empty(), 1.0, InstantSource.system());

        public Options {
            Objects.requireNonNull(exporter, "exporter");
            Objects.requireNonNull(clock, "clock");
        }

        public Options withExporter(Exporter exporter) {
            return new Options(Optional.of(exporter), sampleRatio, clock);
        }

        /** La proporción se recorta a [0, 1]. */
        public Options withSampleRatio(double ratio) {
            return new Options(exporter, Math.min(Math.max(ratio, 0), 1), clock);
        }

        public Options withClock(InstantSource clock) {
            return new Options(exporter, sampleRatio, clock);
        }
    }

    private final Options options;

    public VanillaTracer() {
        this(Options.DEFAULTS);
    }

    public VanillaTracer(Options options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override
    public Started start(Context ctx, String name, StartConfig config) {
        SpanContext parent = SpanContext.NONE;
        if (!config.newRoot()) {
            parent = config.remoteParent().filter(SpanContext::isValid)
                    .orElseGet(() -> Traces.fromContext(ctx).spanContext());
        }
        SpanContext sc;
        Optional<String> parentId;
        if (parent.isValid()) {
            sc = new SpanContext(parent.traceId(), randomId(8), parent.sampled());
            parentId = Optional.of(parent.spanId());
        } else {
            String traceId = randomId(16);
            sc = new SpanContext(traceId, randomId(8), sample(traceId, options.sampleRatio()));
            parentId = Optional.empty();
        }
        VanillaSpan span = new VanillaSpan(sc, parentId, config.kind(), options.clock().instant(), name);
        return new Started(Traces.contextWithSpan(ctx, span), span);
    }

    /** ¿Se muestrea la traza? Decide con los 64 bits bajos de su id, así todos los procesos deciden igual. */
    static boolean sample(String traceId, double ratio) {
        if (ratio >= 1) {
            return true;
        }
        if (ratio <= 0) {
            return false;
        }
        long low = Long.parseUnsignedLong(traceId.substring(16), 16);
        return (double) (low >>> 1) < ratio * 0x1p63;
    }

    /** Un id aleatorio de {@code bytes} bytes, en hexadecimal; nunca todo ceros. */
    private static String randomId(int bytes) {
        byte[] b = new byte[bytes];
        byte[] zero = new byte[bytes];
        do {
            RANDOM.nextBytes(b);
        } while (Arrays.equals(b, zero));
        return HexFormat.of().formatHex(b);
    }

    private final class VanillaSpan implements Span {

        private final SpanContext sc;
        private final Optional<String> parentId;
        private final Kind kind;
        private final Instant start;
        // Lo que sigue se toca con el cerrojo del span.
        private String name;
        private final List<Object> attrs = new ArrayList<>();
        private Throwable error;
        private boolean ended;

        VanillaSpan(SpanContext sc, Optional<String> parentId, Kind kind, Instant start, String name) {
            this.sc = sc;
            this.parentId = parentId;
            this.kind = kind;
            this.start = start;
            this.name = name;
        }

        @Override
        public SpanContext spanContext() {
            return sc;
        }

        @Override
        public synchronized void setName(String name) {
            if (!ended) {
                this.name = name;
            }
        }

        @Override
        public void setAttributes(Object... kv) {
            if (!sc.sampled()) {
                return;
            }
            synchronized (this) {
                if (!ended) {
                    attrs.addAll(Arrays.asList(kv).subList(0, kv.length & ~1)); // sin el último si es impar
                }
            }
        }

        @Override
        public synchronized void recordError(Throwable error) {
            if (error != null && !ended) {
                this.error = error;
            }
        }

        @Override
        public void end() {
            FinishedSpan finished;
            synchronized (this) {
                if (ended) {
                    return;
                }
                ended = true;
                finished = new FinishedSpan(name, kind, sc, parentId, start, options.clock().instant(), attrs,
                        Optional.ofNullable(error));
            }
            if (sc.sampled()) {
                options.exporter().ifPresent(e -> e.export(finished)); // fuera del cerrojo
            }
        }
    }
}
