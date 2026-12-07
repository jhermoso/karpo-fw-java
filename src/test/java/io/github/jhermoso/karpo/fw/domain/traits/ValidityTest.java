package io.github.jhermoso.karpo.fw.domain.traits;

import static io.github.jhermoso.karpo.fw.domain.traits.Samples.JAN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ValidityTest {

    private static Instant day(int n) {
        return JAN.plus(Duration.ofDays(n));
    }

    @Test
    void validity() {
        Contract c = Samples.contract();
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(10)))) {
            Instant end = day(13);
            assertTrue(c.validity.expireAt(end), "expire");
            assertEquals(Optional.of(end), c.validPeriod().to());
            assertFalse(c.validity.expireAt(end), "same end is not a change");
            assertTrue(c.validity.expiresWithin(Duration.ofDays(7)), "warning period semantics");
            assertFalse(c.validity.expiresWithin(Duration.ofDays(1)));
            assertFalse(c.validity.hasExpired());
            assertTrue(c.validity.isCurrentlyValid());
            ValidationException e = assertThrows(ValidationException.class, () -> c.validity.expireAt(day(-1)),
                    "expiring before the start must fail");
            assertEquals(List.of(new FieldError("to", "range", "end must not be before start")), e.errors());
            assertEquals(Optional.of(end), c.validPeriod().to(), "a failed expiry changes nothing");
            assertTrue(c.validity.reopen(), "reopen");
            assertTrue(c.validPeriod().isOpenEnded());
            assertEquals(JAN, c.validPeriod().from());
            assertFalse(c.validity.reopen(), "reopening an open validity is not a change");
        }
    }

    @Test
    void expireAtMovesAnExistingEnd() {
        Validity v = new Validity(ValidPeriod.of(JAN, day(5)));
        assertTrue(v.expireAt(day(3)));
        assertEquals(Optional.of(day(3)), v.validPeriod().to());
    }

    @Test
    void regulatedAndTemporalShareOneValidPeriod() {
        Contract c = Samples.contract();
        Regulated regulated = c;
        Temporal temporal = c;
        assertSame(regulated.validPeriod(), temporal.validPeriod());
        assertEquals(ValidPeriod.openFrom(JAN), temporal.validPeriod());
        assertEquals(Samples.vatLaw(), regulated.regulationSource());
        c.validity.expireAt(day(2));
        assertEquals(ValidPeriod.of(JAN, day(2)), regulated.validPeriod());
        assertEquals(ValidPeriod.of(JAN, day(2)), temporal.validPeriod());
    }

    @Test
    void isValidAtFollowsTheHalfOpenPeriod() {
        Validity v = new Validity(ValidPeriod.of(JAN, day(5)));
        assertFalse(v.isValidAt(JAN.minusNanos(1)));
        assertTrue(v.isValidAt(JAN));
        assertTrue(v.isValidAt(day(5).minusNanos(1)));
        assertFalse(v.isValidAt(day(5)));
    }

    @Test
    void currentStateUsesTheDomainClock() {
        Validity v = new Validity(ValidPeriod.of(JAN, day(5)));
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(5)))) {
            assertTrue(v.hasExpired());
            assertFalse(v.isCurrentlyValid());
        }
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(4)))) {
            assertFalse(v.hasExpired());
            assertTrue(v.isCurrentlyValid());
        }
    }

    @Test
    void expiresWithinIsClosedAtTheFarEdgeAndOpenAtNow() {
        Validity v = new Validity(ValidPeriod.of(JAN, day(5)));
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(5)))) {
            assertFalse(v.expiresWithin(Duration.ofDays(1)), "end == now has already ended");
        }
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(4)))) {
            assertTrue(v.expiresWithin(Duration.ofDays(1)), "end == now + d is within");
            assertFalse(v.expiresWithin(Duration.ofDays(1).minusNanos(1)));
        }
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(6)))) {
            assertFalse(v.expiresWithin(Duration.ofDays(1)), "already ended");
        }
        try (DomainClock.Restore _ = DomainClock.set(InstantSource.fixed(day(4)))) {
            assertFalse(new Validity(ValidPeriod.openFrom(JAN)).expiresWithin(Duration.ofDays(1)), "open-ended");
        }
    }

    @Test
    void rejectsANullPeriod() {
        assertThrows(NullPointerException.class, () -> new Validity(null));
    }
}
