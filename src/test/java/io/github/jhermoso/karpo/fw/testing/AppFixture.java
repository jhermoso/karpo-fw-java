package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.orchestration.Orchestrator;
import io.github.jhermoso.karpo.fw.application.outbox.Recorder;
import io.github.jhermoso.karpo.fw.application.outbox.Relay;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.log.Log;
import java.time.Instant;
import java.util.List;

/**
 * El fixture común de las pruebas de aplicación (el {@code apptest} de Go): un {@link Harness}, un
 * repositorio de {@link Widget}, un orquestador que registra en el outbox y un relay hacia el bus.
 */
public final class AppFixture implements AutoCloseable {

    public static final Instant START = Instant.parse("2026-09-24T10:00:00Z");

    public final Harness h = new Harness(START);
    public final MemoryRepository<WidgetId, Widget> repo = new MemoryRepository<>(h.store, Widget.KIND, Widget::copy);
    public final Orchestrator<WidgetId, Widget> orch;
    public final Relay relay;

    public AppFixture() {
        this(Relay.Options.DEFAULTS.withLogger(Log.discard())); // las pruebas no ensucian la salida
    }

    public AppFixture(Relay.Options relayOptions) {
        orch = Orchestrator.of(repo, h.store, Orchestrator.Options.DEFAULTS.withOutbox(new Recorder(h.outbox)));
        relay = Relay.of(h.outbox, h.registry, h.bus, relayOptions);
    }

    /** Da de alta un widget nuevo con el orquestador. */
    public Widget create(String name) {
        Widget w = Widget.create(name);
        orch.create(Context.root(), w);
        return w;
    }

    /** Los pendientes del outbox. */
    public List<OutboxMessage> pending() {
        return h.outbox.pending(Context.root(), 100, 10);
    }

    @Override
    public void close() {
        h.close();
    }
}
