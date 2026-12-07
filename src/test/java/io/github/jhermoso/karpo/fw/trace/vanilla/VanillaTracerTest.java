package io.github.jhermoso.karpo.fw.trace.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.testing.CapturingLogger;
import io.github.jhermoso.karpo.fw.testing.Threads;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.SpanContext;
import io.github.jhermoso.karpo.fw.trace.StartConfig;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class VanillaTracerTest {

    private static final SpanContext REMOTE =
            SpanContext.parseTraceParent("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01").orElseThrow();

    private static VanillaTracer tracer(Exporter exporter) {
        return new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(exporter));
    }

    /** {@code TestTracer_ParentAndChildShareTheTrace}. */
    @Test
    void parentAndChildShareTheTrace() {
        Recorder rec = new Recorder(0);
        VanillaTracer tr = tracer(rec);
        Tracer.Started parent = tr.start(Context.root(), "parent", StartConfig.DEFAULTS.withKind(Kind.SERVER));
        Span child = tr.start(parent.context(), "child").span();
        child.setAttributes("db.operation", "INSERT", "dangling");
        IllegalStateException boom = new IllegalStateException("boom");
        child.recordError(boom);
        child.recordError(null); // no borra el error
        child.end();
        child.end(); // un segundo end no tiene efecto
        child.setName("late");
        child.setAttributes("late", 1);
        child.recordError(new IllegalStateException("late"));
        parent.span().setName("GET /parties/{id}");
        parent.span().end();

        List<FinishedSpan> spans = rec.spans();
        assertEquals(2, spans.size());
        FinishedSpan c = spans.get(0);
        FinishedSpan p = spans.get(1);
        assertEquals("child", c.name());
        assertEquals("GET /parties/{id}", p.name());
        assertEquals(p.context().traceId(), c.context().traceId());
        assertEquals(Optional.of(p.context().spanId()), c.parentId());
        assertTrue(c.hasParent());
        assertFalse(p.hasParent());
        assertNotEquals(p.context().spanId(), c.context().spanId());
        assertEquals(Optional.of("INSERT"), c.attr("db.operation"));
        assertEquals(List.of("db.operation", "INSERT"), c.attributes());
        assertEquals(Optional.of(boom), c.error());
        assertEquals(Optional.empty(), p.error());
        assertEquals(Kind.SERVER, p.kind());
        assertEquals(Kind.INTERNAL, c.kind());
        assertEquals(1, rec.named("child").size());
        assertEquals(0, rec.named("late").size());
        assertTrue(c.context().isValid() && c.context().sampled());
    }

    /** {@code TestTracer_ContinuesARemoteParent}. */
    @Test
    void continuesARemoteParent() {
        Recorder rec = new Recorder(0);
        VanillaTracer tr = tracer(rec);
        Tracer.Started s = tr.start(Context.root(), "server", StartConfig.DEFAULTS.withRemoteParent(REMOTE));
        assertSame(s.span(), Traces.fromContext(s.context()));
        s.span().end();
        FinishedSpan got = rec.spans().get(0);
        assertEquals(REMOTE.traceId(), got.context().traceId());
        assertEquals(Optional.of(REMOTE.spanId()), got.parentId());
        Span root = tr.start(s.context(), "detached", StartConfig.DEFAULTS.withNewRoot()).span();
        assertNotEquals(REMOTE.traceId(), root.spanContext().traceId());
        // La raíz nueva manda también sobre el padre remoto.
        Span both = tr.start(Context.root(), "x", StartConfig.DEFAULTS.withRemoteParent(REMOTE).withNewRoot()).span();
        assertNotEquals(REMOTE.traceId(), both.spanContext().traceId());
        // Un padre remoto no válido no cuenta: manda el span del contexto.
        Span inner = tr.start(s.context(), "y", StartConfig.DEFAULTS.withRemoteParent(SpanContext.NONE)).span();
        assertEquals(REMOTE.traceId(), inner.spanContext().traceId());
    }

    /** {@code TestTracer_Sampling}. */
    @Test
    void sampling() {
        Recorder rec = new Recorder(0);
        VanillaTracer tr = new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(rec).withSampleRatio(0));
        Tracer.Started s = tr.start(Context.root(), "unsampled");
        assertTrue(s.span().spanContext().isValid());
        assertFalse(s.span().spanContext().sampled());
        Span child = tr.start(s.context(), "child").span();
        assertFalse(child.spanContext().sampled());
        child.end();
        s.span().end();
        assertEquals(0, rec.spans().size());
        Span remote = tr.start(Context.root(), "remote", StartConfig.DEFAULTS.withRemoteParent(REMOTE)).span();
        remote.end();
        assertEquals(1, rec.spans().size());

        VanillaTracer half = new VanillaTracer(VanillaTracer.Options.DEFAULTS.withSampleRatio(0.5));
        int sampled = 0;
        for (int i = 0; i < 2000; i++) {
            if (half.start(Context.root(), "x").span().spanContext().sampled()) {
                sampled++;
            }
        }
        assertTrue(sampled >= 800 && sampled <= 1200, "a 0.5 ratio sampled " + sampled + " of 2000");
    }

    @Test
    void samplingDecisionUsesTheLowHalfOfTheTraceId() {
        String high = "0".repeat(16);
        assertTrue(VanillaTracer.sample(high + "ffffffffffffffff", 1));
        assertFalse(VanillaTracer.sample(high + "0000000000000000", 0));
        assertTrue(VanillaTracer.sample(high + "0000000000000000", 0.5));
        assertTrue(VanillaTracer.sample(high + "7ffffffffffff000", 0.5));
        assertFalse(VanillaTracer.sample(high + "8000000000000000", 0.5));
        assertFalse(VanillaTracer.sample(high + "ffffffffffffffff", 0.5));
        assertTrue(VanillaTracer.sample("f".repeat(16) + "0000000000000001", 0.5));
        assertTrue(VanillaTracer.sample(high + "3ffffffffffff000", 0.25));
        assertFalse(VanillaTracer.sample(high + "4000000000000000", 0.25));
        assertFalse(VanillaTracer.sample(high + "0000000000000000", -1));
    }

    @Test
    void optionsClampTheRatioAndKeepTheRest() {
        VanillaTracer.Options d = VanillaTracer.Options.DEFAULTS;
        assertEquals(Optional.empty(), d.exporter());
        assertEquals(1.0, d.sampleRatio());
        assertEquals(1.0, d.withSampleRatio(7).sampleRatio());
        assertEquals(0.0, d.withSampleRatio(-7).sampleRatio());
        assertEquals(0.25, d.withSampleRatio(0.25).sampleRatio());
        Recorder rec = new Recorder(1);
        InstantSource clock = InstantSource.fixed(Instant.EPOCH);
        VanillaTracer.Options all = d.withExporter(rec).withSampleRatio(0.5).withClock(clock);
        assertEquals(new VanillaTracer.Options(Optional.of(rec), 0.5, clock), all);
        assertEquals(all, d.withClock(clock).withSampleRatio(0.5).withExporter(rec));
        assertThrows(NullPointerException.class, () -> new VanillaTracer(null));
        assertThrows(NullPointerException.class, () -> new VanillaTracer.Options(null, 1, clock));
        assertThrows(NullPointerException.class, () -> new VanillaTracer.Options(Optional.empty(), 1, null));
        // Sin exportador, terminar un span no falla.
        new VanillaTracer().start(Context.root(), "x").span().end();
    }

    @Test
    void unsampledSpansKeepNoAttributes() {
        Recorder rec = new Recorder(0);
        VanillaTracer tr = tracer(rec);
        SpanContext unsampledParent = new SpanContext(REMOTE.traceId(), REMOTE.spanId(), false);
        Span span = tr.start(Context.root(), "x", StartConfig.DEFAULTS.withRemoteParent(unsampledParent)).span();
        span.setAttributes("k", "v");
        span.end();
        assertEquals(List.of(), rec.spans());
    }

    @Test
    void spanTimesComeFromTheClock() {
        Recorder rec = new Recorder(0);
        FakeClock clock = new FakeClock(Instant.parse("2026-01-01T00:00:00Z"));
        VanillaTracer tr = new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(rec).withClock(clock));
        Span span = tr.start(Context.root(), "x").span();
        clock.advance(Duration.ofMillis(1500));
        span.setAttributes("a", 1, "a", 2);
        span.end();
        FinishedSpan f = rec.spans().get(0);
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), f.start());
        assertEquals(Instant.parse("2026-01-01T00:00:01.5Z"), f.end());
        assertEquals(Duration.ofMillis(1500), f.duration());
        assertEquals(Optional.of(2), f.attr("a"));
        assertEquals(Optional.empty(), f.attr("b"));
        assertThrows(UnsupportedOperationException.class, () -> f.attributes().add("x"));
        // Una lista impar (sólo posible construyendo el record a mano): el último suelto no cuenta.
        FinishedSpan odd = new FinishedSpan("x", Kind.INTERNAL, REMOTE, Optional.empty(), f.start(), f.end(),
                List.of("a", 1, "b"), Optional.empty());
        assertEquals(Optional.empty(), odd.attr("b"));
    }

    /** {@code TestRecorder_KeepsTheLastSpans}. */
    @Test
    void recorderKeepsTheLastSpans() {
        Recorder rec = new Recorder(2);
        VanillaTracer tr = tracer(rec);
        for (String n : List.of("a", "b", "c")) {
            tr.start(Context.root(), n).span().end();
        }
        assertEquals(List.of("b", "c"), rec.spans().stream().map(FinishedSpan::name).toList());
        rec.reset();
        assertEquals(List.of(), rec.spans());
        Recorder byDefault = new Recorder(-1);
        VanillaTracer many = tracer(byDefault);
        for (int i = 0; i < 1030; i++) {
            many.start(Context.root(), "s" + i).span().end();
        }
        assertEquals(1024, byDefault.spans().size());
        assertEquals("s6", byDefault.spans().get(0).name());
    }

    /** {@code TestLogExporter_WritesSpansAtDebug}, con un registrador que captura (el JSON llega en log.vanilla). */
    @Test
    void logExporterWritesSpansAtDebug() {
        CapturingLogger logger = new CapturingLogger();
        FakeClock clock = new FakeClock(Instant.parse("2026-01-01T00:00:00Z"));
        VanillaTracer tr = new VanillaTracer(
                VanillaTracer.Options.DEFAULTS.withExporter(new LogExporter(logger)).withClock(clock));
        Tracer.Started parent = tr.start(Context.root(), "parent");
        Span s = tr.start(parent.context(), "db INSERT", StartConfig.DEFAULTS.withKind(Kind.CLIENT)).span();
        s.setAttributes("db.operation", "INSERT");
        s.recordError(new IllegalStateException("boom"));
        clock.advance(Duration.ofNanos(2_345_678));
        s.end();
        parent.span().end();

        assertEquals(2, logger.entries().size());
        assertEquals(2, logger.at(Level.DEBUG).size());
        CapturingLogger.Entry line = logger.entries().get(0);
        assertEquals("span", line.message());
        SpanContext sc = s.spanContext();
        assertEquals(List.of("span", "db INSERT", "kind", "client", "trace_id", sc.traceId(), "span_id", sc.spanId(),
                "duration_ms", 2.345, "parent_span_id", parent.span().spanContext().spanId(), "error", "boom",
                "db.operation", "INSERT"), line.args());
        CapturingLogger.Entry root = logger.entries().get(1);
        assertEquals(List.of("span", "parent", "kind", "internal", "trace_id", sc.traceId(), "span_id",
                parent.span().spanContext().spanId(), "duration_ms", 2.345), root.args());
        assertThrows(NullPointerException.class, () -> new LogExporter(null));
    }

    @Test
    void spansAreSafeAcrossThreads() {
        Recorder rec = new Recorder(0);
        VanillaTracer tr = tracer(rec);
        Tracer.Started parent = tr.start(Context.root(), "parent");
        Threads.race(8, i -> {
            for (int j = 0; j < 50; j++) {
                parent.span().setAttributes("k" + i, j);
                Span child = tr.start(parent.context(), "child").span();
                child.end();
                child.end();
            }
        });
        Threads.race(8, i -> parent.span().end());
        assertEquals(401, rec.spans().size());
        assertEquals(1, rec.named("parent").size());
        assertEquals(800, rec.named("parent").get(0).attributes().size());
        assertEquals(400, rec.named("child").stream().map(f -> f.context().spanId()).distinct().count());
    }
}
