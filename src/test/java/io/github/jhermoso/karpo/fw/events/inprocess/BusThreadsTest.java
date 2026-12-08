package io.github.jhermoso.karpo.fw.events.inprocess;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.events.Events;
import io.github.jhermoso.karpo.fw.events.TestEvents.OrderPlaced;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BusThreadsTest {

    private static final int THREADS = 8;
    private static final int ROUNDS = 300;

    /** Un suscriptor estable recibe todo aunque otros hilos suscriban y den de baja sin parar. */
    @Test
    void aStableSubscriberReceivesEverythingWhileOthersComeAndGo() {
        Bus bus = new Bus();
        AtomicInteger stable = new AtomicInteger();
        AtomicInteger wildcard = new AtomicInteger();
        AtomicInteger transients = new AtomicInteger();
        bus.subscribe(OrderPlaced.TYPE, (ctx, e) -> stable.incrementAndGet());
        bus.subscribe(Events.WILDCARD, (ctx, e) -> wildcard.incrementAndGet());

        Threads.race(THREADS, i -> {
            for (int j = 0; j < ROUNDS; j++) {
                if (i % 2 == 0) {
                    bus.publish(Context.root(), new OrderPlaced(EventMeta.create()));
                } else {
                    Subscription s = bus.subscribe(OrderPlaced.TYPE, (ctx, e) -> transients.incrementAndGet());
                    s.unsubscribe();
                }
            }
        });

        assertEquals(THREADS / 2 * ROUNDS, stable.get());
        assertEquals(THREADS / 2 * ROUNDS, wildcard.get());
        // Todos se dieron de baja: una publicación más sólo llega a los dos estables.
        int before = transients.get();
        bus.publish(Context.root(), new OrderPlaced(EventMeta.create()));
        assertEquals(before, transients.get());
        assertEquals(THREADS / 2 * ROUNDS + 1, stable.get());
    }

    /** Las suscripciones simultáneas no se pierden ni se pisan el identificador. */
    @Test
    void simultaneousSubscriptionsAreAllKeptAndRemovedOneByOne() {
        Bus bus = new Bus();
        AtomicInteger calls = new AtomicInteger();
        Subscription[] subscriptions = new Subscription[THREADS * 50];
        Threads.race(THREADS, i -> {
            for (int j = 0; j < 50; j++) {
                subscriptions[i * 50 + j] = bus.subscribe(OrderPlaced.TYPE, (ctx, e) -> calls.incrementAndGet());
            }
        });
        bus.publish(Context.root(), new OrderPlaced(EventMeta.create()));
        assertEquals(THREADS * 50, calls.get());
        for (int k = 0; k < subscriptions.length; k += 2) {
            subscriptions[k].unsubscribe();
        }
        calls.set(0);
        bus.publish(Context.root(), new OrderPlaced(EventMeta.create()));
        assertEquals(THREADS * 25, calls.get());
    }
}
