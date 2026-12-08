package io.github.jhermoso.karpo.fw.cache.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.testing.Threads;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class MemoryCacheTest {

    private final Context ctx = Context.root();

    @Test
    void basicOperations() {
        MemoryCache<String, Integer> c = new MemoryCache<>();
        assertEquals(Optional.empty(), c.get(ctx, "count"));

        c.set(ctx, "count", 42, Duration.ZERO);
        assertEquals(Optional.of(42), c.get(ctx, "count"));

        c.delete(ctx, "count");
        assertEquals(Optional.empty(), c.get(ctx, "count"));
        c.delete(ctx, "count"); // borrar lo que no está no falla

        c.set(ctx, "a", 1, Duration.ZERO);
        c.set(ctx, "b", 2, Duration.ZERO);
        c.clear(ctx);
        assertEquals(Optional.empty(), c.get(ctx, "a"));
        assertEquals(Optional.empty(), c.get(ctx, "b"));
    }

    @Test
    void ttlWithFakeClock() {
        FakeClock clock = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        MemoryCache<String, String> c = new MemoryCache<>(clock);
        c.set(ctx, "token", "secret123", Duration.ofSeconds(10));

        clock.advance(Duration.ofSeconds(5));
        assertEquals(Optional.of("secret123"), c.get(ctx, "token"));

        clock.advance(Duration.ofSeconds(6));
        assertEquals(Optional.empty(), c.get(ctx, "token"));
        clock.set(Instant.parse("2026-09-23T10:00:00Z"));
        assertEquals(Optional.empty(), c.get(ctx, "token"), "the expired entry was removed, not just hidden");
    }

    @Test
    void anEntryIsStillValidAtItsExactExpiry() {
        FakeClock clock = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        MemoryCache<String, String> c = new MemoryCache<>(clock);
        c.set(ctx, "k", "v", Duration.ofSeconds(10));
        clock.advance(Duration.ofSeconds(10));
        assertEquals(Optional.of("v"), c.get(ctx, "k"), "Go compares with After: the exact instant is still valid");
        clock.advance(Duration.ofNanos(1));
        assertEquals(Optional.empty(), c.get(ctx, "k"));
    }

    @Test
    void aNonPositiveTtlNeverExpires() {
        FakeClock clock = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        MemoryCache<String, String> c = new MemoryCache<>(clock);
        c.set(ctx, "zero", "a", Duration.ZERO);
        c.set(ctx, "negative", "b", Duration.ofSeconds(-1));
        clock.advance(Duration.ofDays(3650));
        assertEquals(Optional.of("a"), c.get(ctx, "zero"));
        assertEquals(Optional.of("b"), c.get(ctx, "negative"));
    }

    @Test
    void setReplacesTheValueAndItsExpiry() {
        FakeClock clock = new FakeClock(Instant.parse("2026-09-23T10:00:00Z"));
        MemoryCache<String, String> c = new MemoryCache<>(clock);
        c.set(ctx, "k", "old", Duration.ofSeconds(1));
        c.set(ctx, "k", "new", Duration.ZERO);
        clock.advance(Duration.ofHours(1));
        assertEquals(Optional.of("new"), c.get(ctx, "k"));
    }

    @Test
    @Timeout(10)
    void concurrent() {
        MemoryCache<Integer, Integer> c = new MemoryCache<>();
        Threads.race(50, n -> {
            c.set(ctx, n, n * 10, Duration.ZERO);
            assertEquals(Optional.of(n * 10), c.get(ctx, n));
        });
    }

    @Test
    void nullsAreRejected() {
        MemoryCache<String, String> c = new MemoryCache<>();
        assertThrows(NullPointerException.class, () -> new MemoryCache<String, String>(null));
        assertThrows(NullPointerException.class, () -> c.get(null, "k"));
        assertThrows(NullPointerException.class, () -> c.get(ctx, null));
        assertThrows(NullPointerException.class, () -> c.set(null, "k", "v", Duration.ZERO));
        assertThrows(NullPointerException.class, () -> c.set(ctx, null, "v", Duration.ZERO));
        assertThrows(NullPointerException.class, () -> c.set(ctx, "k", null, Duration.ZERO));
        assertThrows(NullPointerException.class, () -> c.set(ctx, "k", "v", null));
        assertThrows(NullPointerException.class, () -> c.delete(null, "k"));
        assertThrows(NullPointerException.class, () -> c.delete(ctx, null));
        assertThrows(NullPointerException.class, () -> c.clear(null));
    }
}
