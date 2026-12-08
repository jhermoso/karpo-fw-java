package io.github.jhermoso.karpo.fw.trace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpanContextTest {

    private static final String TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String SPAN = "00f067aa0ba902b7";
    private static final String VALID = "00-" + TRACE + "-" + SPAN + "-01";

    private static void accepted(String header, boolean sampled) {
        assertEquals(Optional.of(new SpanContext(TRACE, SPAN, sampled)), SpanContext.parseTraceParent(header), header);
    }

    private static void rejected(String header) {
        assertEquals(Optional.empty(), SpanContext.parseTraceParent(header), header);
    }

    /** {@code TestParseTraceParent}. */
    @Test
    void parseTraceParent() {
        accepted(VALID, true);
        accepted("00-" + TRACE + "-" + SPAN + "-00", false);
        accepted("  " + VALID + " ", true);
        accepted("01-" + TRACE + "-" + SPAN + "-01", true);
        accepted("01-" + TRACE + "-" + SPAN + "-01-extra", true);
        rejected(VALID + "-extra");
        rejected("ff-" + TRACE + "-" + SPAN + "-01");
        rejected("00-00000000000000000000000000000000-" + SPAN + "-01");
        rejected("00-" + TRACE + "-0000000000000000-01");
        rejected(VALID.toUpperCase(java.util.Locale.ROOT));
        rejected("00-" + TRACE + "-" + SPAN);
        rejected("00-4bf92f3577b34da6a3ce929d0e0e473z-" + SPAN + "-01");
        rejected(VALID.replace('-', '_'));
        rejected("");
        rejected("a".repeat(200));
    }

    /** Lo que la tabla de Go no separa: cada guion, cada trozo y el bit de muestreo. */
    @Test
    void parseTraceParentEdges() {
        rejected("00_" + TRACE + "-" + SPAN + "-01");
        rejected("00-" + TRACE + "_" + SPAN + "-01");
        rejected("00-" + TRACE + "-" + SPAN + "_01");
        rejected("0g-" + TRACE + "-" + SPAN + "-01");
        rejected("00-" + TRACE + "-00f067aa0ba902bZ-01");
        rejected("00-" + TRACE + "-" + SPAN + "-0G");
        rejected("01-" + TRACE + "-" + SPAN + "-01extra");
        rejected("00-" + TRACE + "-" + SPAN + "-0"); // 54
        accepted("fe-" + TRACE + "-" + SPAN + "-03", true);
        accepted("00-" + TRACE + "-" + SPAN + "-02", false);
        accepted("00-" + TRACE + "-" + SPAN + "-1f", true);
        accepted("00-" + TRACE + "-" + SPAN + "-fe", false);
        rejected("00-" + TRACE.replace('4', '/') + "-" + SPAN + "-01");
        rejected("00-" + TRACE.replace('4', ':') + "-" + SPAN + "-01");
        rejected("00-" + TRACE.replace('4', '`') + "-" + SPAN + "-01");
        rejected("00-" + TRACE.replace('4', 'g') + "-" + SPAN + "-01");
        assertThrows(NullPointerException.class, () -> SpanContext.parseTraceParent(null));
    }

    /** {@code TestTraceParent_RoundTrip}. */
    @Test
    void traceParentRoundTrip() {
        SpanContext sc = SpanContext.parseTraceParent(VALID).orElseThrow();
        assertEquals(TRACE, sc.traceId());
        assertEquals(SPAN, sc.spanId());
        assertTrue(sc.sampled());
        assertEquals(Optional.of(VALID), sc.traceParent());
        assertEquals(Optional.of("00-" + TRACE + "-" + SPAN + "-00"), new SpanContext(TRACE, SPAN, false).traceParent());
        assertEquals(Optional.empty(), SpanContext.NONE.traceParent());
    }

    @Test
    void identifiersAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE.substring(1), SPAN, false));
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE + "0", SPAN, false));
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE.toUpperCase(java.util.Locale.ROOT), SPAN, false));
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE, SPAN.substring(1), false));
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE, SPAN + "0", false));
        assertThrows(IllegalArgumentException.class, () -> new SpanContext(TRACE, "00f067aa0ba902bZ", false));
        assertThrows(NullPointerException.class, () -> new SpanContext(null, SPAN, false));
        assertThrows(NullPointerException.class, () -> new SpanContext(TRACE, null, false));
        assertFalse(SpanContext.NONE.isValid());
        assertFalse(new SpanContext(TRACE, "0".repeat(16), true).isValid());
        assertFalse(new SpanContext("0".repeat(32), SPAN, true).isValid());
        assertTrue(new SpanContext(TRACE, SPAN, false).isValid());
    }

    /** {@code TestNoop_LeavesContextUntouched}. */
    @Test
    void noopLeavesTheContextUntouched() {
        Context ctx = Context.root();
        Tracer.Started started = Tracer.noop().start(ctx, "anything", StartConfig.DEFAULTS.withKind(Kind.SERVER));
        assertSame(ctx, started.context());
        Span span = started.span();
        span.setName("x");
        span.setAttributes("k", "v");
        span.recordError(new IllegalStateException("boom"));
        span.end();
        assertFalse(span.spanContext().isValid());
        assertSame(span, Traces.fromContext(ctx));
        assertEquals(List.of(), Traces.logAttrs(ctx));
        assertSame(ctx, Tracer.noop().start(ctx, "default config").context());
    }

    @Test
    void contextCarriesTheSpanAndItsLogAttributes() {
        Span span = new Span() {
            @Override
            public SpanContext spanContext() {
                return new SpanContext(TRACE, SPAN, true);
            }

            @Override
            public void setName(String name) {
            }

            @Override
            public void setAttributes(Object... kv) {
            }

            @Override
            public void recordError(Throwable error) {
            }

            @Override
            public void end() {
            }
        };
        Context ctx = Traces.contextWithSpan(Context.root(), span);
        assertSame(span, Traces.fromContext(ctx));
        assertEquals(List.of("trace_id", TRACE, "span_id", SPAN), Traces.logAttrs(ctx));
        assertEquals("traceparent", Traces.TRACE_PARENT_HEADER);
    }

    /** {@code TestStartConfig}. */
    @Test
    void startConfig() {
        SpanContext parent = SpanContext.parseTraceParent(VALID).orElseThrow();
        StartConfig c = StartConfig.DEFAULTS.withKind(Kind.CONSUMER).withRemoteParent(parent).withNewRoot();
        assertEquals(new StartConfig(Kind.CONSUMER, Optional.of(parent), true), c);
        assertEquals(new StartConfig(Kind.INTERNAL, Optional.empty(), false), StartConfig.DEFAULTS);
        assertEquals(new StartConfig(Kind.CLIENT, Optional.of(parent), false),
                StartConfig.DEFAULTS.withRemoteParent(parent).withKind(Kind.CLIENT));
        assertEquals(new StartConfig(Kind.SERVER, Optional.empty(), true),
                StartConfig.DEFAULTS.withNewRoot().withKind(Kind.SERVER));
        assertEquals(List.of("internal", "server", "client", "producer", "consumer"),
                List.of(Kind.values()).stream().map(Kind::text).toList());
        assertThrows(NullPointerException.class, () -> new StartConfig(null, Optional.empty(), false));
        assertThrows(NullPointerException.class, () -> new StartConfig(Kind.CLIENT, null, false));
    }
}
