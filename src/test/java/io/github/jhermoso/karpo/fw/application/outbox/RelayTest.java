package io.github.jhermoso.karpo.fw.application.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.EventRecorder;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.events.Events;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.metrics.vanilla.Registry;
import io.github.jhermoso.karpo.fw.testing.AppFixture;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import io.github.jhermoso.karpo.fw.testing.Widget;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class RelayTest {

    static OutboxMessage message(String id, Instant at) {
        return new OutboxMessage(id, "widget.renamed", Optional.empty(), Optional.empty(), OptionalLong.empty(),
                RawJson.of("{}"), at, Optional.empty(), Optional.empty(), 0, Optional.empty());
    }

    @Test
    void deliversDecodedEventsAtLeastOnce() {
        try (AppFixture f = new AppFixture()) {
            List<Widget.Renamed> got = new ArrayList<>();
            AtomicBoolean fail = new AtomicBoolean(true);
            List<Optional<String>> causations = new ArrayList<>();
            Events.subscribe(f.h.bus, Widget.Renamed.TYPE, Widget.Renamed.class, (ctx, e) -> {
                if (fail.getAndSet(false)) {
                    throw new IllegalStateException("transient");
                }
                causations.add(Contexts.causationId(ctx));
                got.add(e);
            });
            Widget w = f.create("Alpha");
            f.orch.update(Context.root(), w.id(), (ctx, x) -> x.rename("Beta"));

            assertEquals(1, f.relay.relayOnce(Context.root())); // created entregado, renamed fallido
            List<OutboxMessage> pending = f.pending();
            assertEquals(1, pending.size());
            assertEquals(1, pending.getFirst().attempts());
            assertEquals(Optional.of("transient"), pending.getFirst().lastError());

            assertEquals(1, f.relay.relayOnce(Context.root()));
            assertEquals(1, got.size());
            assertEquals("Alpha", got.getFirst().from());
            assertEquals("Beta", got.getFirst().to());
            assertEquals(Optional.of(w.id().toString()), got.getFirst().meta().aggregateId());
            assertTrue(causations.getFirst().isPresent(), "relay must set the causation id");
            assertTrue(f.pending().isEmpty());
        }
    }

    @Test
    void pendingAgeOfRelaysSharingAName() {
        Registry reg = new Registry();
        Deliver deliver = (ctx, m) -> {
        };
        MemoryOutbox stuck = new MemoryOutbox(new MemoryStore());
        stuck.append(Context.root(), List.of(message("m-1", Instant.now().minus(Duration.ofHours(1)))));
        Relay.Options opts = Relay.Options.DEFAULTS.withLogger(Log.discard())
                .withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg);
        Relay.forwarder(stuck, deliver, opts);
        Relay.forwarder(new MemoryOutbox(new MemoryStore()), deliver, opts);
        OptionalDouble age = reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "outbox");
        assertTrue(age.isPresent() && age.getAsDouble() >= 3500, "the stuck outbox must show: " + age);
        assertEquals(1, reg.seriesLabels(Metrics.OUTBOX_OLDEST_PENDING_AGE).size());

        Relay.forwarder(new MemoryOutbox(new MemoryStore()), deliver, opts.withName("billing"));
        assertEquals(OptionalDouble.of(0), reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "billing"));
    }

    @Test
    void pendingAgeIsMinusOneWhenTheStoreFails() {
        Registry reg = new Registry();
        OutboxStore broken = failingPending(new MemoryOutbox(new MemoryStore()));
        Relay.forwarder(broken, (ctx, m) -> {
        }, Relay.Options.DEFAULTS.withName("broken").withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg));
        assertEquals(OptionalDouble.of(-1), reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "broken"));
    }

    static OutboxStore failingPending(OutboxStore inner) {
        return new OutboxStore() {
            @Override
            public void append(Context ctx, List<OutboxMessage> messages) {
                inner.append(ctx, messages);
            }

            @Override
            public List<OutboxMessage> pending(Context ctx, int limit, int maxAttempts) {
                throw new IllegalStateException("db down");
            }

            @Override
            public void markProcessed(Context ctx, String id) {
                throw new IllegalStateException("mark processed " + id);
            }

            @Override
            public void markFailed(Context ctx, String id, Throwable cause) {
                throw new IllegalStateException("mark failed " + id);
            }
        };
    }

    @Test
    void storeFailuresWhenMarkingAreThrownFirstWithTheRestSuppressed() {
        MemoryOutbox inner = new MemoryOutbox(new MemoryStore());
        inner.append(Context.root(), List.of(message("a", Instant.EPOCH), message("b", Instant.EPOCH.plusSeconds(1))));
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
                throw new IllegalStateException("processed " + id);
            }

            @Override
            public void markFailed(Context ctx, String id, Throwable cause) {
                throw new IllegalStateException("failed " + id);
            }
        };
        Relay r = Relay.forwarder(store, (ctx, m) -> {
            if (m.id().equals("b")) {
                throw new IllegalStateException("boom");
            }
        }, Relay.Options.DEFAULTS.withLogger(Log.discard()));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> r.relayOnce(Context.root()));
        assertEquals("processed a", e.getMessage());
        assertEquals(1, e.getSuppressed().length);
        assertEquals("failed b", e.getSuppressed()[0].getMessage());
    }

    @Test
    void recordUsesTheMetaAndTheContext() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        Context ctx = Contexts.withCausationId(Contexts.withCorrelationId(Context.root(), "corr"), "cause");
        Widget.Created evt = new Widget.Created(EventMeta.forAggregate(Widget.KIND, "w-1", 3), "x");
        Widget.Created anonymous = new Widget.Created(
                new EventMeta("", Instant.EPOCH, Optional.empty(), Optional.empty(), OptionalLong.empty()), "y");
        new Recorder(outbox).record(ctx, List.of(evt, anonymous));
        List<OutboxMessage> all = outbox.all();
        assertEquals(2, all.size());
        OutboxMessage byAnonymous = all.getFirst();
        assertFalse(byAnonymous.id().isEmpty());
        OutboxMessage m = all.get(1);
        assertEquals(evt.meta().eventId(), m.id());
        assertEquals(Widget.Created.TYPE, m.eventType());
        assertEquals(Optional.of(Widget.KIND), m.aggregateType());
        assertEquals(Optional.of("w-1"), m.aggregateId());
        assertEquals(OptionalLong.of(3), m.aggregateVersion());
        assertEquals(Optional.of("corr"), m.correlationId());
        assertEquals(Optional.of("cause"), m.causationId());
        assertEquals(0, m.attempts());
    }

    @Test
    void recordersRunInOrderAndTheFirstFailureStops() {
        List<String> calls = new ArrayList<>();
        IllegalStateException boom = new IllegalStateException("boom");
        EventRecorder a = (ctx, e) -> calls.add("a");
        EventRecorder b = (ctx, e) -> {
            calls.add("b");
            throw boom;
        };
        EventRecorder c = (ctx, e) -> calls.add("c");
        List<Event> none = List.of();
        assertSame(boom, assertThrows(IllegalStateException.class, () -> Recorders.of(a, b, c).record(Context.root(), none)));
        assertEquals(List.of("a", "b"), calls);
        calls.clear();
        Recorders.of(a, c).record(Context.root(), none);
        assertEquals(List.of("a", "c"), calls);
    }

    @Test
    void optionsBatchAndAttempts() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        for (int i = 0; i < 5; i++) {
            outbox.append(Context.root(), List.of(message("m-" + i, Instant.EPOCH.plusSeconds(i))));
        }
        AtomicInteger calls = new AtomicInteger();
        Relay r = Relay.forwarder(outbox, (ctx, m) -> {
            calls.incrementAndGet();
            throw new IllegalStateException("no");
        }, Relay.Options.DEFAULTS.withBatchSize(2).withMaxAttempts(1).withLogger(Log.discard()));
        assertEquals(0, r.relayOnce(Context.root()));
        assertEquals(2, calls.get());
        assertEquals(0, r.relayOnce(Context.root()));
        assertEquals(4, calls.get());
        assertEquals(0, r.relayOnce(Context.root()));
        assertEquals(5, calls.get());
        assertEquals(0, r.relayOnce(Context.root())); // todos aparcados
        assertEquals(5, calls.get());
        assertEquals(Optional.empty(), Relay.Options.DEFAULTS.withName("").name());
    }

    @Test
    @Timeout(10)
    void runDrainsFullBatchesAndReturnsWhenTheContextEnds() throws Exception {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        for (int i = 0; i < 5; i++) {
            outbox.append(Context.root(), List.of(message("m-" + i, Instant.EPOCH.plusSeconds(i))));
        }
        try (Context.Cancelable c = Context.root().withCancel()) {
            AtomicInteger delivered = new AtomicInteger();
            Relay r = Relay.forwarder(outbox, (ctx, m) -> {
                if (delivered.incrementAndGet() == 5) {
                    c.cancel();
                }
            }, Relay.Options.DEFAULTS.withBatchSize(2));
            r.run(c.context(), Duration.ofHours(1));
            assertEquals(5, delivered.get());
        }
    }

    @Test
    @Timeout(10)
    void runLogsAFailedIterationAndKeepsGoing() {
        io.github.jhermoso.karpo.fw.testing.CapturingLogger logger =
                new io.github.jhermoso.karpo.fw.testing.CapturingLogger();
        AtomicInteger rounds = new AtomicInteger();
        OutboxStore failing = new OutboxStore() {
            @Override
            public void append(Context ctx, List<OutboxMessage> messages) {
            }

            @Override
            public List<OutboxMessage> pending(Context ctx, int limit, int maxAttempts) {
                rounds.incrementAndGet();
                throw new IllegalStateException("db down");
            }

            @Override
            public void markProcessed(Context ctx, String id) {
            }

            @Override
            public void markFailed(Context ctx, String id, Throwable cause) {
            }
        };
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofMillis(200))) {
            Relay.forwarder(failing, (ctx, m) -> {
            }, Relay.Options.DEFAULTS.withLogger(logger)).run(c.context(), Duration.ofMillis(20));
        }
        assertTrue(rounds.get() >= 2, "rounds: " + rounds.get());
        assertTrue(logger.messages().contains("outbox relay iteration failed"));
    }

    @Test
    @Timeout(10)
    void runReturnsWhenInterrupted() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        Relay r = Relay.forwarder(outbox, (ctx, m) -> {
        }, Relay.Options.DEFAULTS);
        Thread.currentThread().interrupt();
        r.run(Context.root(), Duration.ofHours(1));
        assertTrue(Thread.interrupted());
    }

    /** Divergencia 50: un Error de la entrega cuenta como desenlace «error». */
    @Test
    void anErrorFromDeliveryIsCountedAsAnError() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        new Recorder(outbox).record(Context.root(),
                List.of(new Widget.Created(EventMeta.forAggregate(Widget.KIND, "w-1", 1), "x")));
        io.github.jhermoso.karpo.fw.testing.CapturingMeter meter = new io.github.jhermoso.karpo.fw.testing.CapturingMeter();
        Relay r = Relay.forwarder(outbox, (ctx, m) -> {
            throw new AssertionError("broken");
        }, Relay.Options.DEFAULTS.withLogger(Log.discard())
                .withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), meter));
        assertThrows(AssertionError.class, () -> r.relayOnce(Context.root()));
        assertTrue(meter.named(Metrics.OUTBOX_RELAYED).getFirst().labels().contains("error"));
    }
}
