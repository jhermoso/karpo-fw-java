package io.github.jhermoso.karpo.fw.cache.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.testing.Threads;
import io.github.jhermoso.karpo.fw.time.Clock;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Contrato de concurrencia de la caché (docs/correspondencias.md, §6). */
class MemoryCacheThreadsTest {

    private final Context ctx = Context.root();

    @Test
    @Timeout(10)
    void fiftyThreadsEachSeeTheirOwnValue() {
        MemoryCache<Integer, Integer> c = new MemoryCache<>();
        Threads.race(50, n -> {
            for (int k = 0; k < 200; k++) {
                c.set(ctx, n, n * 10 + k, Duration.ZERO);
                assertEquals(Optional.of(n * 10 + k), c.get(ctx, n));
            }
        });
        for (int n = 0; n < 50; n++) {
            assertEquals(Optional.of(n * 10 + 199), c.get(ctx, n));
        }
    }

    /**
     * La ventana que Go deja abierta (divergencia 29), de forma determinista: mientras {@code get}
     * evalúa una entrada caducada, otro {@code set} guarda un valor nuevo bajo la misma clave. El
     * valor nuevo tiene que seguir ahí.
     */
    @Test
    void aSetDuringTheExpiryCheckIsNotLost() {
        FakeClock base = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        AtomicReference<Runnable> duringNow = new AtomicReference<>(() -> { });
        Clock clock = new Clock() {
            @Override
            public Instant now() {
                Runnable hook = duringNow.getAndSet(() -> { });
                hook.run();
                return base.now();
            }

            @Override
            public Duration since(Instant t) {
                return base.since(t);
            }

            @Override
            public void sleep(Duration d) {
                base.sleep(d);
            }
        };
        MemoryCache<String, String> c = new MemoryCache<>(clock);
        c.set(ctx, "k", "old", Duration.ofSeconds(1));
        base.advance(Duration.ofSeconds(5));
        duringNow.set(() -> c.set(ctx, "k", "new", Duration.ZERO));

        assertEquals(Optional.empty(), c.get(ctx, "k"), "the read saw the expired entry");
        assertEquals(Optional.of("new"), c.get(ctx, "k"), "the concurrent set survived");
    }

    @Test
    @Timeout(10)
    void readersAndWritersOfAnExpiringKey() {
        FakeClock clock = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        MemoryCache<String, Integer> c = new MemoryCache<>(clock);
        AtomicInteger wrong = new AtomicInteger();
        Threads.race(8, i -> {
            for (int k = 0; k < 2000; k++) {
                if (i == 0) {
                    clock.advance(Duration.ofMillis(1));
                } else if (i % 2 == 0) {
                    c.set(ctx, "k", 7, Duration.ofMillis(3));
                } else if (c.get(ctx, "k").filter(v -> v != 7).isPresent()) {
                    wrong.incrementAndGet();
                }
            }
        });
        assertEquals(0, wrong.get());
        c.set(ctx, "k", 7, Duration.ZERO);
        assertEquals(Optional.of(7), c.get(ctx, "k"));
    }
}
