package io.github.jhermoso.karpo.fw.application.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.Outcomes;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.json.JsonCodecException;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.metrics.vanilla.Registry;
import io.github.jhermoso.karpo.fw.testing.CapturingLogger;
import io.github.jhermoso.karpo.fw.testing.MemoryInbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import io.github.jhermoso.karpo.fw.testing.Threads;
import io.github.jhermoso.karpo.fw.trace.vanilla.FinishedSpan;
import io.github.jhermoso.karpo.fw.trace.vanilla.VanillaTracer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class ConsumerTest {

    private static final String TYPE = Fixtures.AccountOpenedV1.TYPE;
    private static final RawJson DATA = RawJson.of("{\"accountId\":\"acc-1\",\"owner\":\"ana\",\"extra\":\"ignored\"}");

    private static Envelope env(Optional<String> id, String type, RawJson data) {
        return new Envelope(id, type, "accounts", Optional.empty(), Fixtures.AT, Optional.of("corr-9"),
                Optional.empty(), data);
    }

    @Test
    void inboxMakesRedeliveryHarmless() {
        MemoryStore store = new MemoryStore();
        Consumer c = new Consumer("crm", new MemoryInbox(store), store);
        assertEquals("crm", c.name());
        List<String> seen = new ArrayList<>();
        AtomicBoolean fail = new AtomicBoolean(true);
        List<String> wrongContext = new ArrayList<>();
        c.handle(TYPE, Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
            if (!Contexts.causationId(ctx).equals(env.id()) || !Contexts.correlationId(ctx).equals(Optional.of("corr-9"))) {
                wrongContext.add(env.id().orElse(""));
            }
            if (fail.getAndSet(false)) {
                throw new IllegalStateException("transient");
            }
            seen.add(e.owner());
        });
        Envelope env = env(Optional.of("m-1"), TYPE, DATA);
        assertThrows(IllegalStateException.class, () -> c.handleMessage(Context.root(), env));
        for (int i = 0; i < 3; i++) {
            c.handleMessage(Context.root(), env);
        }
        assertEquals(List.of("ana"), seen);
        assertTrue(wrongContext.isEmpty(), "context must carry the message ids");
        c.handleMessage(Context.root(), env(Optional.of("m-2"), "other.thing.v1", DATA)); // tipo desconocido: se confirma
        assertThrows(ValidationException.class, () -> c.handleMessage(Context.root(), env(Optional.empty(), TYPE, DATA)));
        assertEquals(List.of(TYPE), c.types());
    }

    @Test
    void panicsAndEnvelopesWithoutIdAreCounted() {
        MemoryStore store = new MemoryStore();
        io.github.jhermoso.karpo.fw.trace.vanilla.Recorder spans = new io.github.jhermoso.karpo.fw.trace.vanilla.Recorder(0);
        Registry reg = new Registry();
        Consumer c = new Consumer("crm", new MemoryInbox(store), store).withTelemetry(Log.discard(),
                new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(spans)), reg);
        IllegalStateException bug = new IllegalStateException("handler bug");
        c.handle(TYPE, Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
            throw bug;
        });
        assertSame(bug, assertThrows(IllegalStateException.class,
                () -> c.handleMessage(Context.root(), env(Optional.of("m-1"), TYPE, DATA))));
        // El sobre sin id, leído del cable con "id":"".
        Envelope noId = Json.decode(RawJson.of("{\"id\":\"\",\"type\":\"" + TYPE + "\",\"source\":\"accounts\","
                + "\"subject\":\"\",\"time\":\"2026-09-27T10:00:00Z\",\"data\":" + DATA.text() + "}"), Envelope.class);
        assertEquals(Optional.empty(), noId.id());
        assertThrows(ValidationException.class, () -> c.handleMessage(Context.root(), noId));
        assertEquals(2, reg.counterValue(Metrics.MESSAGING_HANDLED, "consumer", "crm", "event_type", TYPE, "outcome",
                Outcomes.ERROR));
        List<FinishedSpan> got = spans.spans();
        assertEquals(2, got.size());
        assertTrue(got.get(0).error().isPresent() && got.get(1).error().isPresent());
    }

    @Test
    void undecodableDataIsCountedAsError() {
        MemoryStore store = new MemoryStore();
        Registry reg = new Registry();
        CapturingLogger logger = new CapturingLogger();
        MemoryInbox inbox = new MemoryInbox(store);
        Consumer c = new Consumer("crm", inbox, store).withTelemetry(logger,
                io.github.jhermoso.karpo.fw.trace.Tracer.noop(), reg);
        c.handle(TYPE, Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
        });
        assertThrows(JsonCodecException.class,
                () -> c.handleMessage(Context.root(), env(Optional.of("m-1"), TYPE, RawJson.of("{}"))));
        assertEquals(1, reg.counterValue(Metrics.MESSAGING_HANDLED, "consumer", "crm", "event_type", TYPE, "outcome",
                Outcomes.ERROR));
        assertEquals(List.of("integration message failed"), logger.messages());
        // La reclamación se deshizo: el mismo id con datos buenos se procesa.
        c.handleMessage(Context.root(), env(Optional.of("m-1"), TYPE, DATA));
        assertEquals(1, reg.counterValue(Metrics.MESSAGING_HANDLED, "consumer", "crm", "event_type", TYPE, "outcome",
                Outcomes.OK));
        assertEquals(1, reg.histogramCount(Metrics.MESSAGING_LAG, "consumer", "crm", "event_type", TYPE));
        c.handleMessage(Context.root(), env(Optional.of("m-1"), TYPE, DATA));
        assertEquals(1, reg.counterValue(Metrics.MESSAGING_HANDLED, "consumer", "crm", "event_type", TYPE, "outcome",
                Messaging.OUTCOME_DUPLICATE));
        c.handleMessage(Context.root(), env(Optional.of("m-9"), "x.y.v1", DATA));
        assertEquals(1, reg.counterValue(Metrics.MESSAGING_HANDLED, "consumer", "crm", "event_type", "other", "outcome",
                Messaging.OUTCOME_IGNORED));
    }

    @Test
    @Timeout(10)
    void handlersCanBeRegisteredWhileMessagesAreHandled() {
        MemoryStore store = new MemoryStore();
        Consumer c = new Consumer("crm", new MemoryInbox(store), store);
        c.handle(TYPE, Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
        });
        Threads.race(4, i -> {
            for (int j = 0; j < 200; j++) {
                if (i % 2 == 0) {
                    c.handleMessage(Context.root(), env(Optional.of(i + "-" + j), TYPE, DATA));
                } else {
                    c.handle("t" + i + "-" + j + ".x.v1", Fixtures.AccountOpenedV1.class, (ctx, e, env) -> {
                    });
                }
            }
        });
        assertEquals(401, c.types().size());
    }
}
