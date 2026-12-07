package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.InstantSource;
import org.junit.jupiter.api.Test;

class DomainClockTest {

    private static final Instant T1 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2027-01-01T00:00:00Z");

    @Test
    void nowFollowsTheSystemClockByDefault() {
        Instant before = Instant.now();
        Instant now = DomainClock.now();
        Instant after = Instant.now();
        assertFalse(now.isBefore(before));
        assertFalse(now.isAfter(after));
    }

    @Test
    void setReplacesTheClockAndCloseRestoresThePreviousOne() {
        try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(T1))) {
            assertEquals(T1, DomainClock.now());
            try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(T2))) {
                assertEquals(T2, DomainClock.now());
            }
            assertEquals(T1, DomainClock.now(), "closing the inner one restores the outer one");
        }
        assertFalse(DomainClock.now().isBefore(Instant.now().minusSeconds(60)), "back to the system clock");
    }

    @Test
    void setSystemGoesBackToTheSystemClock() {
        try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(T1))) {
            try (DomainClock.Restore _ = DomainClock.set(InstantSource.system())) {
                assertFalse(DomainClock.now().isBefore(Instant.now().minusSeconds(60)));
            }
            assertEquals(T1, DomainClock.now());
        }
    }

    @Test
    void nullSourceIsRejectedAndLeavesTheClockAlone() {
        try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(T1))) {
            assertThrows(NullPointerException.class, () -> DomainClock.set(null));
            assertEquals(T1, DomainClock.now());
        }
    }
}
