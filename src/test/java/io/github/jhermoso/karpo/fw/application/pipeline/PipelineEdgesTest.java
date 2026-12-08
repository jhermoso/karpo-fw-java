package io.github.jhermoso.karpo.fw.application.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Handler;
import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.testing.CapturingLogger;
import io.github.jhermoso.karpo.fw.testing.CapturingMeter;
import io.github.jhermoso.karpo.fw.testing.MemoryIdempotencyStore;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PipelineEdgesTest {

    private static double number(Object o) {
        return ((Number) o).doubleValue();
    }

    @Test
    void retryStopsAtExactlyTheGivenAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        Handler<Integer, Integer> h = Handler.chain((ctx, in) -> {
            attempts.incrementAndGet();
            throw new ConflictException("stale");
        }, Pipeline.retryOnConflict(2, Duration.ZERO));
        assertThrows(ConflictException.class, () -> h.handle(Context.root(), 0));
        assertEquals(2, attempts.get());
    }

    @Test
    void loggingReturnsTheResultAndMeasuresInMilliseconds() {
        CapturingLogger logger = new CapturingLogger();
        Handler<String, String> h = Handler.chain((ctx, in) -> in + "!", Pipeline.logging(logger));
        assertEquals("a!", h.handle(Context.root(), "a"));
        double ms = number(logger.entries().getFirst().attr("duration_ms").orElseThrow());
        assertTrue(ms >= 0 && ms < 60_000, "duration_ms: " + ms);
        assertEquals(Optional.empty(), logger.entries().getFirst().attr("correlation_id"));
    }

    @Test
    void observedMeasuresInSecondsAndLogsInMilliseconds() {
        CapturingLogger logger = new CapturingLogger();
        CapturingMeter meter = new CapturingMeter();
        Handler<String, String> h = Handler.chain((ctx, in) -> {
            throw new NotFoundException("x");
        }, Pipeline.observed(String.class, logger, Tracer.noop(), meter));
        assertThrows(NotFoundException.class, () -> h.handle(Context.root(), "a"));
        double seconds = meter.named(Metrics.USE_CASE_DURATION).getFirst().value();
        assertTrue(seconds >= 0 && seconds < 60, "seconds: " + seconds);
        CapturingLogger.Entry line = logger.at(Level.DEBUG).getFirst();
        double ms = number(line.attr("duration_ms").orElseThrow());
        assertTrue(ms >= 0 && ms < 60_000, "duration_ms: " + ms);
        assertEquals(Optional.empty(), line.attr("correlation_id"));
        Handler<String, String> ok = Handler.chain((ctx, in) -> in,
                Pipeline.observed(String.class, Log.discard(), Tracer.noop(), meter));
        assertEquals("b", ok.handle(Contexts.withCorrelationId(Context.root(), "c"), "b"));
        assertThrows(NotFoundException.class, () -> h.handle(Contexts.withCorrelationId(Context.root(), "flow-1"), "a"));
        assertEquals(Optional.of("flow-1"), logger.at(Level.DEBUG).get(1).attr("correlation_id"));
    }

    @Test
    void idempotentLetsUnkeyedRequestsThroughAndTreatsAnEmptyKeyAsNone() {
        AtomicInteger calls = new AtomicInteger();
        Handler<Object, String> h = Handler.chain((ctx, in) -> {
            calls.incrementAndGet();
            return "x";
        }, Pipeline.idempotent(String.class, new MemoryIdempotencyStore(), Duration.ofHours(1)));
        assertEquals("x", h.handle(Context.root(), 1));
        assertEquals("x", h.handle(Context.root(), 1));
        PipelineTest.OpenWidget empty = new PipelineTest.OpenWidget("A", Optional.of(""));
        h.handle(Context.root(), empty);
        h.handle(Context.root(), empty);
        assertEquals(4, calls.get());
    }

    @Test
    void theAuthenticatedSubjectOwnsTheKey() {
        UUID subject = UUID.generate();
        Context ctx = Authz.withContext(Context.root(), AuthorizationContext.builder("t1", subject, "ana",
                ActorKind.HUMAN).actorPartyId(UUID.generate()).build());
        assertEquals("t1/" + subject, Pipeline.caller(ctx));
    }

    /** Divergencia 50: un Error del manejador cuenta como desenlace «error». */
    @Test
    void observedCountsAnErrorAsAnError() {
        CapturingLogger logger = new CapturingLogger();
        CapturingMeter meter = new CapturingMeter();
        Handler<String, String> h = Handler.chain((ctx, in) -> {
            try {
                Thread.sleep(5); // unos milisegundos: así se distinguen las unidades
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new AssertionError("broken");
        }, Pipeline.observed(String.class, logger, Tracer.noop(), meter));
        assertThrows(AssertionError.class, () -> h.handle(Context.root(), "a"));
        assertTrue(meter.named(Metrics.USE_CASE_DURATION).getFirst().labels().contains("error"));
        assertEquals(1, logger.at(Level.ERROR).size());
        double ms = number(logger.at(Level.ERROR).getFirst().attr("duration_ms").orElseThrow());
        assertTrue(ms >= 4 && ms < 60_000, "duration_ms: " + ms);
    }
}
