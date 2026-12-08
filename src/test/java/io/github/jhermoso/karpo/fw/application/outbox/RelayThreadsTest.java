package io.github.jhermoso.karpo.fw.application.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.metrics.vanilla.Registry;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import io.github.jhermoso.karpo.fw.testing.Threads;
import io.github.jhermoso.karpo.fw.testing.Widget;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class RelayThreadsTest {

    @Test
    @Timeout(10)
    void concurrentRelaysDeliverEveryMessageAtLeastOnce() {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        for (int i = 0; i < 200; i++) {
            outbox.append(Context.root(), List.of(RelayTest.message(String.format("m-%03d", i), Instant.EPOCH.plusSeconds(i))));
        }
        Set<String> delivered = ConcurrentHashMap.newKeySet();
        Relay r = Relay.forwarder(outbox, (ctx, m) -> delivered.add(m.id()), Relay.Options.DEFAULTS.withBatchSize(10));
        AtomicInteger total = new AtomicInteger();
        Threads.race(4, i -> {
            int n;
            do {
                n = r.relayOnce(Context.root());
                total.addAndGet(n);
            } while (n > 0);
        });
        assertEquals(200, delivered.size());
        long processed = outbox.all().stream().filter(m -> outbox.isProcessed(m.id())).count();
        assertEquals(200, processed);
        assertTrue(total.get() >= 200, "at least once: " + total.get());
        assertTrue(outbox.pending(Context.root(), 1000, 10).isEmpty());
    }

    @Test
    @Timeout(10)
    void concurrentRecordersLoseNoMessage() {
        MemoryStore store = new MemoryStore();
        MemoryOutbox outbox = new MemoryOutbox(store);
        Recorder rec = new Recorder(outbox);
        Threads.race(8, i -> {
            for (int j = 0; j < 50; j++) {
                store.run(Context.root(), ctx -> rec.record(ctx,
                        List.of(new Widget.Created(EventMeta.forAggregate(Widget.KIND, "w", 1), "n"))));
            }
        });
        List<OutboxMessage> all = outbox.all();
        assertEquals(400, all.size());
        Set<String> ids = new HashSet<>();
        all.forEach(m -> ids.add(m.id()));
        assertEquals(400, ids.size());
    }

    @Test
    @Timeout(10)
    void runReturnsWhenCanceledFromAnotherThread() throws Exception {
        MemoryOutbox outbox = new MemoryOutbox(new MemoryStore());
        Relay r = Relay.forwarder(outbox, (ctx, m) -> {
        }, Relay.Options.DEFAULTS);
        CountDownLatch done = new CountDownLatch(1);
        try (Context.Cancelable c = Context.root().withCancel()) {
            Thread t = Thread.ofPlatform().start(() -> {
                r.run(c.context(), Duration.ofHours(1));
                done.countDown();
            });
            c.cancel();
            t.join();
        }
        assertEquals(0, done.getCount());
    }

    @Test
    @Timeout(10)
    void relaysSharingMeterAndNameRegisterOneSeries() {
        Registry reg = new Registry();
        Threads.race(8, i -> Relay.forwarder(new MemoryOutbox(new MemoryStore()), (ctx, m) -> {
        }, Relay.Options.DEFAULTS.withName("shared").withTelemetry(Tracer.noop(), reg)));
        assertEquals(1, reg.seriesLabels(Metrics.OUTBOX_OLDEST_PENDING_AGE).size());
    }
}
