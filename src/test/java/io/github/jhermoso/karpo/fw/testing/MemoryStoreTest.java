package io.github.jhermoso.karpo.fw.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.PageRequest;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.spec.Order;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Los dobles de prueba: deshacer, anidar, ir en serie y las reglas de versión del repositorio. */
class MemoryStoreTest {

    private static final Context CTX = Context.root();
    private static final Instant AT = Instant.parse("2026-09-24T10:00:00Z");

    private final MemoryStore store = new MemoryStore();
    private final MemoryRepository<WidgetId, Widget> repo = new MemoryRepository<>(store, Widget.KIND, Widget::copy);

    private static OutboxMessage message(String id, Instant at, int attempts) {
        return new OutboxMessage(id, "t", Optional.empty(), Optional.empty(), OptionalLong.empty(), RawJson.of("{}"), at,
                Optional.empty(), Optional.empty(), attempts, Optional.empty());
    }

    @Test
    void aFailingUnitUndoesEverythingInReverseOrder() {
        MemoryOutbox outbox = new MemoryOutbox(store);
        MemoryInbox inbox = new MemoryInbox(store);
        MemoryAuditLog audit = new MemoryAuditLog(store);
        Widget kept = Widget.create("kept");
        store.run(CTX, ctx -> repo.save(ctx, kept));
        List<String> undone = new ArrayList<>();
        Widget fresh = Widget.create("fresh");
        IllegalStateException boom = new IllegalStateException("boom");

        assertSame(boom, assertThrows(IllegalStateException.class, () -> store.run(CTX, ctx -> {
            assertTrue(store.inUnit(ctx));
            store.onRollback(ctx, () -> undone.add("first"));
            store.onRollback(ctx, () -> undone.add("second"));
            repo.save(ctx, fresh);
            kept.rename("changed");
            repo.save(ctx, kept);
            repo.delete(ctx, kept);
            outbox.append(ctx, List.of(message("m-1", AT, 0)));
            assertTrue(inbox.claim(ctx, "c", "m-1"));
            throw boom;
        })));

        assertEquals(List.of("second", "first"), undone);
        assertEquals(0, fresh.version());
        assertEquals(1, kept.version());
        assertEquals("kept", repo.get(CTX, kept.id()).name());
        assertThrows(NotFoundException.class, () -> repo.get(CTX, fresh.id()));
        assertEquals(List.of(), outbox.all());
        assertTrue(inbox.claim(CTX, "c", "m-1"));
        assertFalse(inbox.claim(CTX, "c", "m-1"));
        assertTrue(inbox.claim(CTX, "d", "m-1"));
        assertEquals(List.of(), audit.trail(CTX, Widget.KIND, kept.id().toString()));
        assertFalse(store.inUnit(CTX));
        store.onRollback(CTX, () -> undone.add("outside")); // fuera de una unidad no se apunta nada
        store.run(CTX, ctx -> { });
        assertEquals(2, undone.size());
    }

    @Test
    void aNestedUnitJoinsTheOuterOne() {
        Widget w = Widget.create("w");
        assertThrows(IllegalStateException.class, () -> store.run(CTX, outer -> {
            store.run(outer, inner -> {
                assertSame(outer, inner);
                repo.save(inner, w);
            });
            throw new IllegalStateException("after the nested unit");
        }));
        assertEquals(0, repo.count(CTX, null));
        assertEquals(0, w.version());
    }

    @Test
    void unitsRunOneAtATime() {
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger overlaps = new AtomicInteger();
        AtomicInteger total = new AtomicInteger();
        Threads.race(8, i -> {
            for (int j = 0; j < 200; j++) {
                store.run(CTX, ctx -> {
                    if (inside.incrementAndGet() != 1) {
                        overlaps.incrementAndGet();
                    }
                    total.incrementAndGet();
                    inside.decrementAndGet();
                });
            }
        });
        assertEquals(0, overlaps.get());
        assertEquals(1600, total.get());
    }

    @Test
    void theRepositoryKeepsCopiesAndChecksVersions() {
        Widget w = Widget.create("one");
        repo.save(CTX, w);
        assertEquals(1, w.version());
        assertEquals(1, w.pendingEvents().size()); // los eventos son de quien llama
        Widget read = repo.get(CTX, w.id());
        assertEquals(1, read.version());
        assertEquals(List.of(), read.pendingEvents());
        read.setPrice(7);
        assertEquals(100, repo.get(CTX, w.id()).price());

        ConflictException duplicate =
                assertThrows(ConflictException.class, () -> repo.save(CTX, Widget.reconstitute(w.id(), "x", 1, true)));
        assertEquals(Optional.of("identity already exists"), duplicate.reason());
        repo.save(CTX, read);
        assertEquals(2, read.version());
        ConflictException stale = assertThrows(ConflictException.class, () -> repo.save(CTX, w));
        assertEquals(Optional.of("stale version"), stale.reason());
        assertEquals(Optional.of(Widget.KIND), stale.kind());
        ConflictException staleDelete = assertThrows(ConflictException.class, () -> repo.delete(CTX, w));
        assertEquals(Optional.of("stale version"), staleDelete.reason());
        repo.delete(CTX, read);
        ConflictException gone = assertThrows(ConflictException.class, () -> repo.save(CTX, read));
        assertEquals(Optional.of("aggregate no longer exists"), gone.reason());
        assertThrows(NotFoundException.class, () -> repo.delete(CTX, read));
        try (Context.Cancelable scope = CTX.withCancel()) {
            scope.cancel();
            assertThrows(RuntimeException.class, () -> repo.get(scope.context(), w.id()));
        }
    }

    @Test
    void theRepositoryFindsSortsAndPages() {
        for (String name : List.of("c", "a", "b")) {
            repo.save(CTX, Widget.create(WidgetId.generate(), name, name.equals("a") ? 5 : 50, true));
        }
        List<Order<Widget>> byName = List.of(Widget.NAME.asc());
        assertEquals(List.of("a", "b", "c"), repo.find(CTX, null, byName).stream().map(Widget::name).toList());
        assertEquals(List.of("b", "c"),
                repo.find(CTX, Widget.PRICE.gt(10L), byName).stream().map(Widget::name).toList());
        assertEquals(2, repo.count(CTX, Widget.PRICE.gt(10L)));
        assertTrue(repo.exists(CTX, Widget.NAME.eq("a")));
        assertFalse(repo.exists(CTX, Widget.NAME.eq("z")));
        assertEquals(List.of("c"),
                repo.findPage(CTX, null, PageRequest.of(2, 2, byName)).items().stream().map(Widget::name).toList());
        assertEquals(3, repo.findPage(CTX, null, PageRequest.of(9, 2, byName)).total());
        assertEquals(List.of(), repo.findPage(CTX, null, PageRequest.of(9, 2, byName)).items());
        assertEquals(1, repo.find(CTX, null).get(0).version());
    }

    @Test
    void theOutboxOrdersLimitsAndCountsAttempts() {
        MemoryOutbox outbox = new MemoryOutbox(store);
        outbox.append(CTX, List.of(message("b", AT, 0), message("a", AT, 0), message("z", AT.minusSeconds(1), 0),
                message("tired", AT.minusSeconds(5), 3)));
        assertEquals(List.of("z", "a", "b"), outbox.pending(CTX, 10, 3).stream().map(OutboxMessage::id).toList());
        assertEquals(List.of("z", "a"), outbox.pending(CTX, 2, 3).stream().map(OutboxMessage::id).toList());
        assertEquals(4, outbox.pending(CTX, 0, 4).size());
        outbox.markProcessed(CTX, "z");
        outbox.markProcessed(CTX, "missing");
        assertTrue(outbox.isProcessed("z"));
        assertFalse(outbox.isProcessed("missing"));
        outbox.markFailed(CTX, "a", new IllegalStateException("down"));
        outbox.markFailed(CTX, "a", null);
        outbox.markFailed(CTX, "missing", null);
        OutboxMessage a = outbox.pending(CTX, 10, 3).get(0);
        assertEquals("a", a.id());
        assertEquals(2, a.attempts());
        assertEquals(Optional.of("down"), a.lastError());
        assertEquals(4, outbox.all().size());
    }

    @Test
    void theIdempotencyStoreExpiresWithItsClock() {
        try (Harness h = new Harness(AT)) {
            MemoryIdempotencyStore idem = new MemoryIdempotencyStore(h.clock);
            idem.put(CTX, "short", RawJson.of("1"), Duration.ofSeconds(10));
            idem.put(CTX, "forever", RawJson.of("2"), Duration.ZERO);
            assertEquals(Optional.empty(), idem.get(CTX, "missing"));
            h.clock.advance(Duration.ofSeconds(10));
            assertEquals(Optional.of(RawJson.of("1")), idem.get(CTX, "short"));
            h.clock.advance(Duration.ofSeconds(1));
            assertEquals(Optional.empty(), idem.get(CTX, "short"));
            assertEquals(Optional.of(RawJson.of("2")), idem.get(CTX, "forever"));
            assertEquals(1, idem.size());
            assertEquals(Optional.empty(), new MemoryIdempotencyStore().get(CTX, "k"));
        }
    }

    @Test
    void theHarnessInstallsItsClockAndRestoresIt() {
        try (Harness h = new Harness(AT)) {
            assertEquals(AT, io.github.jhermoso.karpo.fw.domain.DomainClock.now());
            Widget w = Widget.create("w");
            assertEquals(w.pendingEvents().get(0),
                    h.registry.decode(Widget.Created.TYPE, io.github.jhermoso.karpo.fw.events.Registry.encode(w.pendingEvents().get(0))));
            w.rename("v");
            assertEquals(new Widget.Renamed(w.pendingEvents().get(1).meta(), "w", "v"), w.pendingEvents().get(1));
        }
        assertTrue(io.github.jhermoso.karpo.fw.domain.DomainClock.now().isAfter(AT));
    }
}
