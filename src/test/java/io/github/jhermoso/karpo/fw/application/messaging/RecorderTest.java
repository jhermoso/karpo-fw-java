package io.github.jhermoso.karpo.fw.application.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.IntegrationEvent;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RecorderTest {

    @Test
    void translatesInTheUnitOfWork() {
        Context ctx = Contexts.withCorrelationId(Context.root(), "corr-1");
        MemoryStore store = new MemoryStore();
        MemoryOutbox outbox = new MemoryOutbox(store);
        Recorder rec = new Recorder("accounts", outbox);
        rec.on(Fixtures.AccountOpened.TYPE, Fixtures.AccountOpened.class, (c, e) -> List.of(
                new Fixtures.AccountOpenedV1(e.meta().aggregateId().orElseThrow(), e.owner())));
        Fixtures.AccountOpened evt = Fixtures.opened("ana");
        store.run(ctx, c -> rec.record(c, List.of(evt, Fixtures.noted())));
        List<OutboxMessage> msgs = outbox.pending(ctx, 10, 10);
        assertEquals(1, msgs.size(), "only translated events are published");
        Envelope env = Messaging.envelope("accounts", msgs.getFirst());
        assertEquals(Fixtures.AccountOpenedV1.TYPE, env.type());
        assertEquals("accounts", env.source());
        assertEquals(Optional.of("acc-1"), env.subject());
        assertEquals(Optional.of(evt.meta().eventId()), env.causationId());
        assertEquals(Optional.of("corr-1"), env.correlationId());
        assertEquals(evt.meta().occurredAt(), env.occurredAt());
        JsonTrees.assertSameTree("{\"accountId\":\"acc-1\",\"owner\":\"ana\"}", env.data().text());
        assertNotEquals(Optional.of(evt.meta().eventId()), env.id());

        // Un fallo de traducción o un tipo no válido hace fallar la unidad de trabajo.
        IllegalStateException boom = new IllegalStateException("boom");
        rec.on(Fixtures.AccountNoted.TYPE, Fixtures.AccountNoted.class, (c, e) -> {
            throw boom;
        });
        List<Event> both = List.of(Fixtures.opened("luis"), Fixtures.noted());
        assertSame(boom, assertThrows(IllegalStateException.class, () -> store.run(ctx, c -> rec.record(c, both))));
        Recorder bad = new Recorder("accounts", outbox).use((c, e) -> List.<IntegrationEvent>of(new Fixtures.BadType()));
        assertEquals("accounts", bad.source());
        assertThrows(ValidationException.class,
                () -> store.run(ctx, c -> bad.record(c, List.of(Fixtures.noted()))));
        assertEquals(1, outbox.pending(ctx, 10, 10).size(), "failed units of work must not leave messages");
    }

    @Test
    void aTypedTranslatorRejectsAnotherClass() {
        Recorder rec = new Recorder("accounts", new MemoryOutbox(new MemoryStore()));
        rec.on(Fixtures.AccountNoted.TYPE, Fixtures.AccountOpened.class, (c, e) -> List.of());
        List<Event> noted = List.of(Fixtures.noted());
        assertThrows(IllegalStateException.class, () -> rec.record(Context.root(), noted));
    }

    @Test
    void aDomainEventWithoutJsonShapeCanBeTranslated() {
        record Shapeless(io.github.jhermoso.karpo.fw.domain.EventMeta meta, java.time.Duration d) implements Event {
            @Override
            public String eventType() {
                return "accounts.shapeless";
            }
        }
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        Recorder rec = new Recorder("accounts", outbox);
        rec.on("accounts.shapeless", Shapeless.class, (c, e) -> List.of(new Fixtures.AccountOpenedV1("a", "b")));
        rec.record(Context.root(), List.of(new Shapeless(io.github.jhermoso.karpo.fw.domain.EventMeta.create(),
                java.time.Duration.ZERO)));
        assertEquals(1, outbox.all().size());
    }
}
