package io.github.jhermoso.karpo.fw.application.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.testing.CapturingMeter;
import io.github.jhermoso.karpo.fw.testing.MemoryInbox;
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
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ConsumerTelemetryTest {

    private static final String TYPE = Fixtures.AccountOpenedV1.TYPE;
    private static final RawJson DATA = RawJson.of("{\"accountId\":\"acc-1\",\"owner\":\"ana\"}");

    @Test
    void spansAndLagOnlyForHandledMessages() {
        MemoryStore store = new MemoryStore();
        Recorder spans = new Recorder(0);
        CapturingMeter meter = new CapturingMeter();
        Consumer c = new Consumer("crm", new MemoryInbox(store), store);
        assertSame(c, c.handle(TYPE, Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
        }));
        assertSame(c, c.withTelemetry(Log.discard(), new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(spans)),
                meter));
        Envelope env = new Envelope(Optional.of("m-1"), TYPE, "accounts", Optional.empty(), Fixtures.AT,
                Optional.of("corr"), Optional.of("cause"), DATA);
        try (var _ = DomainClock.set(new FakeClock(Fixtures.AT.plusMillis(2500)))) {
            c.handleMessage(Context.root(), env);
            c.handleMessage(Context.root(), env); // duplicado: sin observación de retraso
        }
        List<CapturingMeter.Observation> lag = meter.named(Metrics.MESSAGING_LAG);
        assertEquals(1, lag.size());
        assertEquals(2.5, lag.getFirst().value());
        List<FinishedSpan> got = spans.spans();
        assertEquals(2, got.size());
        FinishedSpan first = got.getFirst();
        assertEquals("consume " + TYPE, first.name());
        assertEquals(Kind.CONSUMER, first.kind());
        assertEquals(Optional.of("crm"), first.attr("consumer"));
        assertEquals(Optional.of(TYPE), first.attr("event_type"));
        assertEquals(Optional.of("m-1"), first.attr("message_id"));
        assertEquals(Optional.of("corr"), first.attr("correlation_id"));
        assertEquals(Optional.of("cause"), first.attr("causation_id"));
        assertEquals(Optional.of("ok"), first.attr("outcome"));
        assertEquals(Optional.of(Messaging.OUTCOME_DUPLICATE), got.get(1).attr("outcome"));
        Envelope bare = new Envelope(Optional.of("m-2"), TYPE, "accounts", Optional.empty(), Fixtures.AT.plusSeconds(60),
                Optional.empty(), Optional.empty(), DATA);
        try (var _ = DomainClock.set(new FakeClock(Fixtures.AT))) {
            c.handleMessage(Context.root(), bare);
        }
        assertEquals(0.0, meter.named(Metrics.MESSAGING_LAG).get(1).value(), "a message from the future has no lag");
        FinishedSpan third = spans.spans().get(2);
        assertEquals(Optional.empty(), third.attr("correlation_id"));
        assertEquals(Optional.empty(), third.attr("causation_id"));
    }

    @Test
    void envelopeLeavesEmptyIdsOut() {
        OutboxMessage m = new OutboxMessage("", TYPE, Optional.empty(), Optional.of(""), OptionalLong.empty(), DATA,
                Instant.EPOCH, Optional.empty(), Optional.empty(), 0, Optional.empty());
        Envelope env = Messaging.envelope("accounts", m);
        assertEquals(Optional.empty(), env.id());
        assertEquals(Optional.empty(), env.subject());
    }

    @Test
    void anEventWithoutIdIsNoCausation() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        io.github.jhermoso.karpo.fw.application.messaging.Recorder rec =
                new io.github.jhermoso.karpo.fw.application.messaging.Recorder("accounts", outbox);
        assertSame(rec, rec.on(Fixtures.AccountNoted.TYPE, Fixtures.AccountNoted.class,
                (ctx, e) -> List.of(new Fixtures.AccountOpenedV1("a", "b"))));
        rec.record(Context.root(), List.of(new Fixtures.AccountNoted(new EventMeta("", Instant.EPOCH, Optional.empty(),
                Optional.empty(), OptionalLong.empty()))));
        assertTrue(outbox.all().getFirst().causationId().isEmpty());
    }
}
