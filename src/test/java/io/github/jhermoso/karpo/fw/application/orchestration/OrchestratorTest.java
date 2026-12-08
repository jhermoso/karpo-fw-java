package io.github.jhermoso.karpo.fw.application.orchestration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.events.Events;
import io.github.jhermoso.karpo.fw.testing.AppFixture;
import io.github.jhermoso.karpo.fw.testing.Harness;
import io.github.jhermoso.karpo.fw.testing.MemoryRepository;
import io.github.jhermoso.karpo.fw.testing.Widget;
import io.github.jhermoso.karpo.fw.testing.WidgetId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class OrchestratorTest {

    @Test
    void recordsEventsInTheSameUnitOfWork() {
        try (AppFixture f = new AppFixture()) {
            Context ctx = Contexts.withCorrelationId(Context.root(), "corr-42");
            Widget w = Widget.create("Alpha");
            f.orch.create(ctx, w);
            assertTrue(w.pendingEvents().isEmpty());
            assertEquals(1, w.version());
            Widget renamed = f.orch.update(ctx, w.id(), (c, x) -> x.rename("Beta"));
            assertEquals("Beta", renamed.name());
            assertEquals(2, renamed.version());
            List<OutboxMessage> msgs = f.pending();
            assertEquals(2, msgs.size());
            assertEquals("repotest.widget_created", msgs.get(0).eventType());
            assertEquals("repotest.widget_renamed", msgs.get(1).eventType());
            assertEquals(Optional.of(w.id().toString()), msgs.get(1).aggregateId());
            assertEquals(OptionalLong.of(2), msgs.get(1).aggregateVersion());
            assertEquals(Optional.of("corr-42"), msgs.get(1).correlationId());
        }
    }

    @Test
    void failedBehaviourPersistsNothing() {
        try (AppFixture f = new AppFixture()) {
            Widget w = f.create("Alpha");
            int before = f.pending().size();
            assertThrows(RuleViolationException.class, () -> f.orch.update(Context.root(), w.id(), (c, x) -> {
                x.rename("Changed");
                throw new RuleViolationException("widget.frozen", "widget is frozen");
            }));
            assertEquals("Alpha", f.repo.get(Context.root(), w.id()).name());
            assertEquals(before, f.pending().size());
        }
    }

    @Test
    void executeReturnsTypedResult() {
        try (AppFixture f = new AppFixture()) {
            Widget w = f.create("Alpha");
            String old = f.orch.execute(Context.root(), w.id(), (c, x) -> {
                String prev = x.name();
                x.rename("Gamma");
                return prev;
            });
            assertEquals("Alpha", old);
        }
    }

    @Test
    void deleteAndNotFound() {
        try (AppFixture f = new AppFixture()) {
            Widget w = f.create("Alpha");
            f.orch.delete(Context.root(), w.id());
            assertThrows(NotFoundException.class, () -> f.orch.update(Context.root(), w.id(), (c, x) -> {
            }));
            assertThrows(NotFoundException.class, () -> f.orch.delete(Context.root(), w.id()));
        }
    }

    @Test
    void publishesAfterCommit() {
        try (Harness h = new Harness(Instant.now())) {
            MemoryRepository<WidgetId, Widget> repo = new MemoryRepository<>(h.store, Widget.KIND, Widget::copy);
            Orchestrator<WidgetId, Widget> orch = Orchestrator.of(repo, h.store,
                    Orchestrator.Options.DEFAULTS.withPublisher(h.bus));
            assertSame(repo, orch.repository());
            List<String> seen = new ArrayList<>();
            Events.subscribe(h.bus, Widget.Created.TYPE, Widget.Created.class, (c, e) -> seen.add(e.name()));
            orch.create(Context.root(), Widget.create("Alpha"));
            assertEquals(List.of("Alpha"), seen);
        }
        try (Harness failing = new Harness(Instant.now())) {
            IllegalStateException down = new IllegalStateException("down");
            List<IllegalStateException> errors = new ArrayList<>(List.of(down));
            failing.bus.subscribe(Events.WILDCARD, (c, e) -> {
                throw errors.removeFirst();
            });
            MemoryRepository<WidgetId, Widget> repo = new MemoryRepository<>(failing.store, Widget.KIND, Widget::copy);
            Orchestrator<WidgetId, Widget> orch = Orchestrator.of(repo, failing.store,
                    Orchestrator.Options.DEFAULTS.withPublisher(failing.bus));
            Widget w2 = Widget.create("Beta");
            EventsNotPublishedException e = assertThrows(EventsNotPublishedException.class, () -> {
                orch.create(Context.root(), w2);
            });
            assertSame(down, e.getCause());
            assertEquals(EventsNotPublishedException.MESSAGE + ": down", e.getMessage());
            assertEquals("Beta", orch.repository().get(Context.root(), w2.id()).name());
            // dos eventos en una operación: el segundo fallo va suprimido
            EventsNotPublishedException e2 = assertThrows(EventsNotPublishedException.class,
                    () -> orch.update(Context.root(), w2.id(), (c, x) -> {
                        errors.add(new IllegalStateException("first"));
                        errors.add(new IllegalStateException("second"));
                        x.rename("Gamma");
                        x.rename("Delta");
                    }));
            assertEquals("first", e2.getCause().getMessage());
            assertEquals(1, e2.getSuppressed().length);
            assertEquals("second", e2.getSuppressed()[0].getMessage());
        }
    }
}
