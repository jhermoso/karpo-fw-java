package io.github.jhermoso.karpo.fw.time.fake;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.testing.Threads;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class FakeClockTest {

    private static final Instant START = Instant.parse("2026-09-23T12:00:00Z");

    @Test
    void fakeClock() {
        FakeClock clk = new FakeClock(START);
        assertEquals(START, clk.now());

        clk.advance(Duration.ofMinutes(5));
        Instant expected = START.plus(Duration.ofMinutes(5));
        assertEquals(expected, clk.now());
        assertEquals(Duration.ofMinutes(5), clk.since(START));

        clk.sleep(Duration.ofHours(1));
        assertEquals(Duration.ofHours(1), clk.since(expected));

        Instant newDate = Instant.parse("2027-01-01T00:00:00Z");
        clk.set(newDate);
        assertEquals(newDate, clk.now());
    }

    @Test
    void itIsAnInstantSource() {
        FakeClock clk = new FakeClock(START);
        assertEquals(START, clk.instant());
        clk.advance(Duration.ofSeconds(1));
        assertEquals(START.plusSeconds(1), clk.instant());
        java.time.InstantSource source = clk;
        assertEquals(START.plusSeconds(1), source.instant());
    }

    @Test
    void nullsAreRejected() {
        FakeClock clk = new FakeClock(START);
        assertThrows(NullPointerException.class, () -> new FakeClock(null));
        assertThrows(NullPointerException.class, () -> clk.since(null));
        assertThrows(NullPointerException.class, () -> clk.sleep(null));
        assertThrows(NullPointerException.class, () -> clk.advance(null));
        assertThrows(NullPointerException.class, () -> clk.set(null));
    }

    @Test
    @Timeout(10)
    void concurrentAdvancesAreNotLost() {
        FakeClock clk = new FakeClock(START);
        Threads.race(8, i -> {
            for (int k = 0; k < 1000; k++) {
                if (i % 2 == 0) {
                    clk.advance(Duration.ofMillis(1));
                } else {
                    clk.sleep(Duration.ofMillis(1));
                }
            }
        });
        assertEquals(Duration.ofMillis(8000), clk.since(START));
    }
}
