package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ValidPeriodTest {

    private static final Instant JAN = Instant.parse("2025-01-01T00:00:00Z");
    private static final Instant MID = Instant.parse("2025-01-15T00:00:00Z");
    private static final Instant FEB = Instant.parse("2025-02-01T00:00:00Z");
    private static final Instant MAR = Instant.parse("2025-03-01T00:00:00Z");

    @Test
    void validPeriod() {
        ValidPeriod p = ValidPeriod.of(JAN, FEB);
        // Semiabierto [from, to): los periodos consecutivos nunca se solapan.
        assertTrue(p.isActiveAt(JAN));
        assertFalse(p.isActiveAt(FEB));
        assertTrue(p.hasExpiredAt(FEB));
        ValidPeriod next = ValidPeriod.openFrom(FEB);
        assertFalse(p.overlaps(next), "consecutive periods must not overlap");
        assertTrue(next.isOpenEnded());
        assertThrows(ValidationException.class, () -> ValidPeriod.of(FEB, JAN), "end before start accepted");
        // Terminar en el instante del inicio da el periodo vacío: nunca en vigor, no se solapa con nada.
        ValidPeriod empty = ValidPeriod.of(JAN, JAN);
        assertTrue(empty.isEmpty());
        assertFalse(p.isEmpty());
        assertFalse(next.isEmpty());
        assertTrue(next.closeAt(FEB).isEmpty(), "closing at the start");
        assertFalse(empty.isActiveAt(JAN));
        assertTrue(empty.hasExpiredAt(JAN));
        assertEquals(Optional.of(Duration.ZERO), empty.duration(), "an empty period holds no instant");
        ValidPeriod inside = ValidPeriod.of(MID, MID);
        assertFalse(empty.overlaps(p));
        assertFalse(p.overlaps(empty));
        assertFalse(inside.overlaps(p));
        assertFalse(p.overlaps(inside));
        assertFalse(empty.overlaps(empty), "an empty period overlaps nothing");
        assertThrows(ValidationException.class,
            () -> ValidPeriod.betweenDates(Date.of(2025, 1, 2), Date.of(2025, 1, 1), ZoneOffset.UTC),
            "whole days need a last day not before the first");
        // Las dos idas y vueltas JSON de Go quedan pendientes de la capa de serialización.

        try (DomainClock.Restore _ = DomainClock.set(() -> MID)) {
            assertTrue(p.isActive(), "isActive must use the domain clock");
            assertFalse(p.hasExpired());
            ValidPeriod days = ValidPeriod.betweenDates(Date.of(2025, 1, 1), Date.of(2025, 1, 31), ZoneOffset.UTC);
            assertEquals(p, days, "whole-day period");
        }
    }

    @Test
    void everyErrorCode() {
        assertInvalid("from", "required", "start is required", () -> ValidPeriod.openFrom(null));
        assertInvalid("from", "required", "start is required", () -> ValidPeriod.of(null, FEB));
        assertInvalid("to", "range", "end must not be before start", () -> ValidPeriod.of(FEB, FEB.minusNanos(1)));
        assertInvalid("to", "range", "end must not be before start",
            () -> ValidPeriod.openFrom(FEB).closeAt(JAN));
        assertInvalid("to", "range", "last day must not be before the first",
            () -> ValidPeriod.betweenDates(Date.of(2025, 1, 2), Date.of(2025, 1, 1), ZoneOffset.UTC));
        assertThrows(NullPointerException.class, () -> new ValidPeriod(JAN, null));
        assertThrows(NullPointerException.class, () -> ValidPeriod.of(JAN, null));
    }

    @Test
    void theFirstInstantOfYearOneIsAValidStart() {
        // Go lo rechaza por ser el valor cero de time.Time; aquí la ausencia es null.
        Instant goZero = Instant.parse("0001-01-01T00:00:00Z");
        assertEquals(goZero, ValidPeriod.openFrom(goZero).from());
    }

    @Test
    void accessorsAndEquality() {
        ValidPeriod p = ValidPeriod.of(JAN, FEB);
        assertEquals(JAN, p.from());
        assertEquals(Optional.of(FEB), p.to());
        assertFalse(p.isOpenEnded());
        assertEquals(Optional.empty(), ValidPeriod.openFrom(JAN).to());
        assertEquals(p, new ValidPeriod(JAN, Optional.of(FEB)));
        assertNotEquals(p, ValidPeriod.openFrom(JAN));
        assertNotEquals(p, ValidPeriod.of(JAN, MAR));
        assertEquals(p.closeAt(MAR), ValidPeriod.of(JAN, MAR));
        assertEquals(p, ValidPeriod.openFrom(JAN).closeAt(FEB));
    }

    @Test
    void openNowStartsAtTheDomainClock() {
        try (DomainClock.Restore _ = DomainClock.set(() -> MID)) {
            ValidPeriod p = ValidPeriod.openNow();
            assertEquals(MID, p.from());
            assertTrue(p.isOpenEnded());
            assertTrue(p.isActive());
            assertFalse(p.hasExpired());
        }
    }

    @Test
    void activeAndExpiredAtTheBorders() {
        ValidPeriod p = ValidPeriod.of(JAN, FEB);
        assertFalse(p.isActiveAt(JAN.minusNanos(1)));
        assertTrue(p.isActiveAt(FEB.minusNanos(1)));
        assertFalse(p.isActiveAt(MAR));
        assertFalse(p.hasExpiredAt(FEB.minusNanos(1)));
        assertTrue(p.hasExpiredAt(MAR));
        ValidPeriod open = ValidPeriod.openFrom(JAN);
        assertTrue(open.isActiveAt(Instant.parse("9999-01-01T00:00:00Z")));
        assertFalse(open.isActiveAt(JAN.minusNanos(1)));
        assertFalse(open.hasExpiredAt(Instant.parse("9999-01-01T00:00:00Z")));

        try (DomainClock.Restore _ = DomainClock.set(() -> FEB)) {
            assertFalse(p.isActive());
            assertTrue(p.hasExpired());
        }
        try (DomainClock.Restore _ = DomainClock.set(() -> JAN.minusSeconds(1))) {
            assertFalse(p.isActive());
            assertFalse(p.hasExpired());
        }
    }

    @Test
    void emptinessAndDuration() {
        assertFalse(ValidPeriod.of(JAN, JAN.plusNanos(1)).isEmpty());
        assertFalse(ValidPeriod.openFrom(JAN).isEmpty());
        assertEquals(Optional.empty(), ValidPeriod.openFrom(JAN).duration());
        assertEquals(Optional.of(Duration.ofDays(31)), ValidPeriod.of(JAN, FEB).duration());
        // Go satura en unos 292 años; aquí sale la duración real.
        Instant far = Instant.parse("2525-01-01T00:00:00Z");
        assertEquals(Optional.of(Duration.ofDays(182_621)), ValidPeriod.of(JAN, far).duration());
    }

    @Test
    void overlaps() {
        ValidPeriod janFeb = ValidPeriod.of(JAN, FEB);
        ValidPeriod midMar = ValidPeriod.of(MID, MAR);
        ValidPeriod febMar = ValidPeriod.of(FEB, MAR);
        ValidPeriod openJan = ValidPeriod.openFrom(JAN);
        ValidPeriod openMar = ValidPeriod.openFrom(MAR);
        assertTrue(janFeb.overlaps(midMar));
        assertTrue(midMar.overlaps(janFeb));
        assertTrue(janFeb.overlaps(janFeb));
        assertFalse(janFeb.overlaps(febMar));
        assertFalse(febMar.overlaps(janFeb));
        assertTrue(openJan.overlaps(openMar));
        assertTrue(openMar.overlaps(openJan));
        assertTrue(openJan.overlaps(febMar));
        assertTrue(febMar.overlaps(openJan));
        assertFalse(openMar.overlaps(janFeb));
        assertFalse(janFeb.overlaps(openMar));
        assertFalse(febMar.overlaps(openMar));
        assertFalse(openMar.overlaps(febMar));
        // Un vacío dentro de un abierto tampoco se solapa.
        assertFalse(openJan.overlaps(ValidPeriod.of(MID, MID)));
        assertFalse(ValidPeriod.of(MID, MID).overlaps(openJan));
    }

    @Test
    void betweenDatesUsesTheZone() {
        ZoneId madrid = ZoneId.of("Europe/Madrid");
        ValidPeriod day = ValidPeriod.betweenDates(Date.of(2025, 7, 1), Date.of(2025, 7, 1), madrid);
        assertEquals(Instant.parse("2025-06-30T22:00:00Z"), day.from());
        assertEquals(Optional.of(Instant.parse("2025-07-01T22:00:00Z")), day.to());
        // El día del cambio de hora de primavera tiene 23 horas.
        ValidPeriod shortDay = ValidPeriod.betweenDates(Date.of(2025, 3, 30), Date.of(2025, 3, 30), madrid);
        assertEquals(Optional.of(Duration.ofHours(23)), shortDay.duration());
    }
}
