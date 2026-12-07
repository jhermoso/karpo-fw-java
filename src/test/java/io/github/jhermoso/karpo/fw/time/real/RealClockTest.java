package io.github.jhermoso.karpo.fw.time.real;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class RealClockTest {

    private final Clock clock = new RealClock();

    @Test
    void nowFollowsTheSystemClock() {
        Instant before = Instant.now();
        Instant now = clock.now();
        Instant instant = clock.instant();
        Instant after = Instant.now();
        assertFalse(now.isBefore(before));
        assertFalse(instant.isBefore(now));
        assertFalse(after.isBefore(instant));
    }

    @Test
    void sinceMeasuresFromThePast() {
        Duration elapsed = clock.since(Instant.now().minusSeconds(60));
        assertTrue(elapsed.compareTo(Duration.ofSeconds(60)) >= 0, elapsed.toString());
        assertTrue(elapsed.compareTo(Duration.ofSeconds(120)) < 0, elapsed.toString());
        assertTrue(clock.since(Instant.now().plusSeconds(60)).isNegative());
    }

    @Test
    @Timeout(10)
    void sleepWaits() {
        long before = System.nanoTime();
        clock.sleep(Duration.ofMillis(30));
        assertTrue(System.nanoTime() - before >= Duration.ofMillis(25).toNanos());
        clock.sleep(Duration.ZERO);
        clock.sleep(Duration.ofSeconds(-5)); // no espera ni lanza
    }

    @Test
    @Timeout(10)
    void anInterruptedSleepReturnsAndKeepsTheFlag() {
        Thread.currentThread().interrupt();
        clock.sleep(Duration.ofMinutes(5));
        assertTrue(Thread.interrupted(), "the interrupt flag is restored");
    }

    @Test
    void nullsAreRejected() {
        assertThrows(NullPointerException.class, () -> clock.since(null));
        assertThrows(NullPointerException.class, () -> clock.sleep(null));
    }
}
