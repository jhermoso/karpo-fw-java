package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.DateBacked;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class DateTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");

    @Test
    void date() {
        Date d = Date.of(2024, 1, 31);
        assertEquals(Date.of(2024, 2, 29), d.addMonths(1), "month arithmetic must clamp to the end of month");
        assertEquals(Date.of(2025, 2, 28), d.addMonths(13));
        assertEquals(Date.of(2024, 2, 1), d.addDays(1));
        assertEquals(30, d.daysUntil(Date.of(2024, 3, 1)));
        assertThrows(io.github.jhermoso.karpo.fw.domain.ValidationException.class, () -> Date.of(2023, 2, 29),
            "invalid calendar date accepted");
        Date p = Date.parse("2025-12-24");
        assertEquals("2025-12-24", p.toString());
        assertEquals(DayOfWeek.WEDNESDAY, p.weekday());
        // El JSON de Go queda pendiente de la capa de serialización.
        Instant at = Instant.parse("2026-01-01T23:30:00Z");
        try (DomainClock.Restore _ = DomainClock.set(() -> at)) {
            assertEquals(Date.of(2026, 1, 1), Date.today());
            assertEquals(Date.of(2026, 1, 2), Date.today(MADRID),
                "today must use the domain clock and the requested location");
            assertEquals(Date.of(2026, 1, 1), Date.today(ZoneOffset.UTC));
        }
    }

    @Test
    void ofValidatesTheCalendarAndTheYear() {
        assertEquals("0001-01-01", Date.of(1, 1, 1).toString());
        assertEquals("9999-12-31", Date.of(9999, 12, 31).toString());
        assertEquals("2024-02-29", Date.of(2024, 2, 29).toString());
        assertInvalid("date", "calendar", "2023-02-29 is not a valid date", () -> Date.of(2023, 2, 29));
        assertInvalid("date", "calendar", "2023-02-30 is not a valid date", () -> Date.of(2023, 2, 30));
        assertInvalid("date", "calendar", "0000-01-01 is not a valid date", () -> Date.of(0, 1, 1));
        assertInvalid("date", "calendar", "10000-01-01 is not a valid date", () -> Date.of(10000, 1, 1));
        assertInvalid("date", "calendar", "2023-13-01 is not a valid date", () -> Date.of(2023, 13, 1));
        assertInvalid("date", "calendar", "2023-00-10 is not a valid date", () -> Date.of(2023, 0, 10));
        assertInvalid("date", "calendar", "2023-01-00 is not a valid date", () -> Date.of(2023, 1, 0));
        assertInvalid("date", "calendar", "-001-01-01 is not a valid date", () -> Date.of(-1, 1, 1));
    }

    @Test
    void parseIsStrict() {
        assertEquals(Date.of(2025, 2, 3), Date.parse("2025-02-03"));
        // Go acepta el año 0000 al analizar (no al construir con NewDate).
        assertEquals("0000-01-01", Date.parse("0000-01-01").toString());
        assertEquals(0, Date.parse("0000-01-01").year());
        for (String bad : List.of("10000-01-01", "+2025-12-24", "2025-2-3", "2025-02-30", "", "2025-13-01",
            "2025-00-10", "2025-01-00", "2025/01/01", " 2025-01-01", "2025-01-01 ", "2025-01-01T00:00:00Z",
            "٢٠٢٥-01-01", "-025-01-01", "2025-01-1", "20250101")) {
            assertInvalid("date", "format", "expected YYYY-MM-DD, got \"" + bad + "\"", () -> Date.parse(bad));
        }
        assertThrows(NullPointerException.class, () -> Date.parse(null));
    }

    @Test
    void parts() {
        Date d = Date.of(2025, 12, 24);
        assertEquals(2025, d.year());
        assertEquals(Month.DECEMBER, d.month());
        assertEquals(24, d.day());
        assertEquals(LocalDate.of(2025, 12, 24), d.baseDate());
        assertEquals(LocalDate.of(2025, 12, 24), d.value());
        assertInstanceOf(DateBacked.class, d);
        assertEquals(d, new Date(LocalDate.of(2025, 12, 24)));
        assertThrows(NullPointerException.class, () -> new Date(null));
        // El constructor canónico no limita el año, como DateOf en Go.
        assertEquals("12345-01-02", new Date(LocalDate.of(12345, 1, 2)).toString());
        assertEquals("0005-03-04", new Date(LocalDate.of(5, 3, 4)).toString());
    }

    @Test
    void instants() {
        Date d = Date.of(2026, 7, 1);
        assertEquals(Instant.parse("2026-07-01T00:00:00Z"), d.toInstant());
        assertEquals(Instant.parse("2026-06-30T22:00:00Z"), d.toInstant(MADRID));
        assertEquals(d, Date.of(Instant.parse("2026-06-30T22:00:00Z"), MADRID));
        assertEquals(Date.of(2026, 6, 30), Date.of(Instant.parse("2026-06-30T22:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void arithmetic() {
        assertEquals(Date.of(2025, 2, 28), Date.of(2025, 1, 31).addMonths(1));
        assertEquals(Date.of(2023, 11, 30), Date.of(2024, 1, 31).addMonths(-2));
        assertEquals(Date.of(2024, 1, 30), Date.of(2024, 1, 31).addDays(-1));
        // Más allá de 9999 no lanza y escribe el año con cinco cifras (borde no garantizado).
        assertEquals("10000-01-01", Date.of(9999, 12, 31).addDays(1).toString());
        // Go satura en unos 292 años; aquí sale el número real de días.
        assertEquals(146_097, Date.of(2000, 1, 1).daysUntil(Date.of(2400, 1, 1)));
        assertEquals(-30, Date.of(2024, 3, 1).daysUntil(Date.of(2024, 1, 31)));
        assertEquals(0, Date.of(2024, 3, 1).daysUntil(Date.of(2024, 3, 1)));
        assertEquals(DayOfWeek.MONDAY, Date.of(2026, 12, 7).weekday());
    }

    @Test
    void order() {
        Date a = Date.of(2025, 1, 1);
        Date b = Date.of(2025, 1, 2);
        assertTrue(a.compareTo(b) < 0);
        assertTrue(b.compareTo(a) > 0);
        assertEquals(0, a.compareTo(Date.of(2025, 1, 1)));
        assertTrue(a.before(b));
        assertFalse(b.before(a));
        assertFalse(a.before(a));
        assertTrue(b.after(a));
        assertFalse(a.after(b));
        assertFalse(a.after(a));
    }
}
