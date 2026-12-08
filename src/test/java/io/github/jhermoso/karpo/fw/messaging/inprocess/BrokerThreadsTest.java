package io.github.jhermoso.karpo.fw.messaging.inprocess;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BrokerThreadsTest {

    private static final int THREADS = 8;
    private static final int ROUNDS = 300;

    /** Un consumidor estable recibe todo aunque otros hilos suscriban y den de baja sin parar. */
    @Test
    void aStableConsumerReceivesEverythingWhileOthersComeAndGo() {
        Broker broker = new Broker();
        AtomicInteger stable = new AtomicInteger();
        AtomicInteger transients = new AtomicInteger();
        broker.subscribe("stable", (ctx, env) -> stable.incrementAndGet(), "t");

        Threads.race(THREADS, i -> {
            for (int j = 0; j < ROUNDS; j++) {
                if (i % 2 == 0) {
                    broker.send(Context.root(), List.of(BrokerTest.envelope("m", "t"), BrokerTest.envelope("n", "t")));
                } else {
                    Subscription s = broker.subscribe("transient-" + i, (ctx, env) -> transients.incrementAndGet());
                    s.unsubscribe();
                }
            }
        });

        assertEquals(THREADS / 2 * ROUNDS * 2, stable.get());
        int before = transients.get();
        broker.send(Context.root(), List.of(BrokerTest.envelope("m", "t")));
        assertEquals(before, transients.get());
    }

    /** Las suscripciones simultáneas no se pierden. */
    @Test
    void simultaneousSubscriptionsAreAllKept() {
        Broker broker = new Broker();
        AtomicInteger calls = new AtomicInteger();
        Threads.race(THREADS, i -> {
            for (int j = 0; j < 50; j++) {
                broker.subscribe("c-" + i, (ctx, env) -> calls.incrementAndGet());
            }
        });
        broker.send(Context.root(), List.of(BrokerTest.envelope("m", "t")));
        assertEquals(THREADS * 50, calls.get());
    }
}
