package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.events.Registry;
import io.github.jhermoso.karpo.fw.events.inprocess.Bus;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import java.time.Instant;

/**
 * Lo que comparten las pruebas de la capa de aplicación: un reloj falso instalado como reloj del
 * dominio (se repone al cerrar), un bus, un almacén, un outbox y el registro con los eventos de
 * {@link Widget}.
 */
public final class Harness implements AutoCloseable {

    public final FakeClock clock;
    public final Bus bus = new Bus();
    public final MemoryStore store = new MemoryStore();
    public final MemoryOutbox outbox = new MemoryOutbox(store);
    public final Registry registry = new Registry();
    private final DomainClock.Restore restore;

    public Harness(Instant initial) {
        clock = new FakeClock(initial);
        restore = DomainClock.set(clock);
        registry.register(Widget.Created.TYPE, Widget.Created.class);
        registry.register(Widget.Renamed.TYPE, Widget.Renamed.class);
    }

    @Override
    public void close() {
        restore.close();
    }
}
