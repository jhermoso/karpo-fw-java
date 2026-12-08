package io.github.jhermoso.karpo.fw.application.orchestration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.events.Events;
import io.github.jhermoso.karpo.fw.testing.Harness;
import io.github.jhermoso.karpo.fw.testing.MemoryRepository;
import io.github.jhermoso.karpo.fw.testing.Widget;
import io.github.jhermoso.karpo.fw.testing.WidgetId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrchestratorDeleteTest {

    @Test
    void deleteRunsTheCheckAndPublishesItsEventsAfterCommit() {
        try (Harness h = new Harness(Instant.now())) {
            MemoryRepository<WidgetId, Widget> repo = new MemoryRepository<>(h.store, Widget.KIND, Widget::copy);
            Orchestrator<WidgetId, Widget> orch = Orchestrator.of(repo, h.store,
                    Orchestrator.Options.DEFAULTS.withPublisher(h.bus));
            List<String> seen = new ArrayList<>();
            Events.subscribe(h.bus, Widget.Renamed.TYPE, Widget.Renamed.class, (c, e) -> seen.add(e.to()));
            Widget w = Widget.create("Alpha");
            orch.create(Context.root(), w);

            assertThrows(RuleViolationException.class, () -> orch.delete(Context.root(), w.id(), (c, x) -> {
                throw new RuleViolationException("widget.locked", "locked");
            }));
            assertEquals("Alpha", repo.get(Context.root(), w.id()).name(), "a failed check deletes nothing");

            orch.delete(Context.root(), w.id(), (c, x) -> x.rename("Gone"));
            assertEquals(List.of("Gone"), seen);
            assertTrue(repo.find(Context.root(), null, List.of()).isEmpty());
        }
    }
}
