package io.github.jhermoso.karpo.fw.application.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.application.outbox.Relay;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.messaging.inprocess.Broker;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MessagingRelayTest {

    @Test
    void throughTheInProcessBroker() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        Recorder rec = new Recorder("accounts", outbox);
        rec.on(Fixtures.AccountOpened.TYPE, Fixtures.AccountOpened.class, (c, e) -> List.of(
                new Fixtures.AccountOpenedV1(e.meta().aggregateId().orElseThrow(), e.owner())));
        rec.record(Context.root(), List.of(Fixtures.opened("ana")));

        Broker broker = new Broker();
        AtomicInteger a = new AtomicInteger();
        AtomicInteger b = new AtomicInteger();
        AtomicInteger other = new AtomicInteger();
        Subscription unsubscribe = broker.subscribe("a", (ctx, env) -> a.incrementAndGet());
        broker.subscribe("b", (ctx, env) -> {
            if (b.incrementAndGet() == 1) {
                throw new IllegalStateException("down");
            }
        }, Fixtures.AccountOpenedV1.TYPE);
        broker.subscribe("c", (ctx, env) -> other.incrementAndGet(), "x.y.v1");
        Relay relay = Messaging.relay("accounts", outbox, broker, Relay.Options.DEFAULTS.withLogger(Log.discard()));
        assertEquals(0, relay.relayOnce(Context.root()), "a consumer failure keeps the message pending");
        assertEquals(1, relay.relayOnce(Context.root()));
        assertEquals(2, a.get());
        assertEquals(2, b.get());
        assertEquals(0, other.get());
        unsubscribe.unsubscribe();
        broker.send(Context.root(), List.of(new Envelope(Optional.of("z"), Fixtures.AccountOpenedV1.TYPE, "accounts",
                Optional.empty(), Fixtures.AT, Optional.empty(), Optional.empty(), RawJson.of("{}"))));
        assertEquals(2, a.get());
    }

    @Test
    void anExplicitNameIsKept() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        io.github.jhermoso.karpo.fw.metrics.vanilla.Registry reg = new io.github.jhermoso.karpo.fw.metrics.vanilla.Registry();
        Messaging.relay("accounts", outbox, (ctx, envs) -> {
        }, Relay.Options.DEFAULTS.withName("custom").withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg));
        Messaging.relay("billing", outbox, (ctx, envs) -> {
        }, Relay.Options.DEFAULTS.withTelemetry(io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg));
        assertEquals(List.of(List.of("outbox", "billing"), List.of("outbox", "custom")),
                reg.seriesLabels(io.github.jhermoso.karpo.fw.metrics.Metrics.OUTBOX_OLDEST_PENDING_AGE).stream().sorted(
                        (x, y) -> x.toString().compareTo(y.toString())).toList());
    }
}
