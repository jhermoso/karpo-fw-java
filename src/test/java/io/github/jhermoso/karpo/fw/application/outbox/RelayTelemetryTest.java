package io.github.jhermoso.karpo.fw.application.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.metrics.vanilla.Registry;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.vanilla.FinishedSpan;
import io.github.jhermoso.karpo.fw.trace.vanilla.Recorder;
import io.github.jhermoso.karpo.fw.trace.vanilla.VanillaTracer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class RelayTelemetryTest {

    private static OutboxMessage message(String id, Optional<String> correlation, Optional<String> causation) {
        return new OutboxMessage(id, "widget.renamed", Optional.empty(), Optional.empty(), OptionalLong.empty(),
                RawJson.of("{}"), Instant.EPOCH, correlation, causation, 0, Optional.empty());
    }

    @Test
    void eachDeliveryHasItsSpanAndItsCount() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        outbox.append(Context.root(), List.of(message("a", Optional.of("corr"), Optional.of("cause")),
                message("b", Optional.empty(), Optional.empty())));
        Recorder spans = new Recorder(0);
        Registry reg = new Registry();
        IllegalStateException down = new IllegalStateException("down");
        Relay r = Relay.forwarder(outbox, (ctx, m) -> {
            if (m.id().equals("b")) {
                throw down;
            }
        }, Relay.Options.DEFAULTS.withName("sales").withLogger(Log.discard())
                .withTelemetry(new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(spans)), reg));
        assertEquals(1, r.relayOnce(Context.root()));
        List<FinishedSpan> got = spans.spans();
        assertEquals(2, got.size());
        FinishedSpan ok = got.get(0);
        assertEquals("outbox relay widget.renamed", ok.name());
        assertEquals(Kind.PRODUCER, ok.kind());
        assertEquals(Optional.of("sales"), ok.attr("outbox"));
        assertEquals(Optional.of("widget.renamed"), ok.attr("event_type"));
        assertEquals(Optional.of("a"), ok.attr("message_id"));
        assertEquals(Optional.of("corr"), ok.attr("correlation_id"));
        assertEquals(Optional.of("cause"), ok.attr("causation_id"));
        assertTrue(ok.error().isEmpty());
        FinishedSpan failed = got.get(1);
        assertEquals(Optional.empty(), failed.attr("correlation_id"));
        assertEquals(Optional.empty(), failed.attr("causation_id"));
        assertSame(down, failed.error().orElseThrow());
        assertEquals(1, reg.counterValue(Metrics.OUTBOX_RELAYED, "event_type", "widget.renamed", "outcome", "ok"));
        assertEquals(1, reg.counterValue(Metrics.OUTBOX_RELAYED, "event_type", "widget.renamed", "outcome", "error"));
    }

    @Test
    void theAgeIsMeasuredWithTheDomainClockInSeconds() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        outbox.append(Context.root(), List.of(message("a", Optional.empty(), Optional.empty())));
        Registry reg = new Registry();
        try (var _ = DomainClock.set(new FakeClock(Instant.EPOCH.plusMillis(90_500)))) {
            Relay.forwarder(outbox, (ctx, m) -> {
            }, Relay.Options.DEFAULTS.withName("aged").withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg));
            assertEquals(OptionalDouble.of(90.5), reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "aged"));
        }
        try (var _ = DomainClock.set(new FakeClock(Instant.EPOCH.minusSeconds(5)))) {
            assertEquals(OptionalDouble.of(0), reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "aged"),
                    "a message from the future is not negative");
        }
    }

    @Test
    void theSameStoreFailureTwiceIsNotSuppressedIntoItself() {
        MemoryOutbox inner = new MemoryOutbox(new MemoryStore());
        inner.append(Context.root(), List.of(message("a", Optional.empty(), Optional.empty()),
                message("b", Optional.empty(), Optional.empty())));
        IllegalStateException same = new IllegalStateException("db down");
        OutboxStore store = new OutboxStore() {
            @Override
            public void append(Context ctx, List<OutboxMessage> messages) {
            }

            @Override
            public List<OutboxMessage> pending(Context ctx, int limit, int maxAttempts) {
                return inner.pending(ctx, limit, maxAttempts);
            }

            @Override
            public void markProcessed(Context ctx, String id) {
                throw same;
            }

            @Override
            public void markFailed(Context ctx, String id, Throwable cause) {
                throw same;
            }
        };
        Relay r = Relay.forwarder(store, (ctx, m) -> {
        }, Relay.Options.DEFAULTS.withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), Meter.noop()));
        assertSame(same, assertThrows(IllegalStateException.class, () -> r.relayOnce(Context.root())));
        assertEquals(0, same.getSuppressed().length);
    }
}
