package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.DateBacked;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Una fecha civil de calendario sin hora ni zona horaria (fechas de nacimiento, fechas contables,
 * vencimientos...).
 */
public record Date(LocalDate value) implements Comparable<Date>, DateBacked {

    private static final Pattern FORMAT = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    public Date {
        Objects.requireNonNull(value, "value");
    }

    /** Valida una fecha de calendario (rechaza 2023-02-30) con el año entre 1 y 9999. */
    public static Date of(int year, int month, int day) {
        if (year >= 1 && year <= 9999) {
            try {
                return new Date(LocalDate.of(year, month, day));
            } catch (DateTimeException _) {
                // No es un día de calendario: el error es el de abajo.
            }
        }
        throw Vocab.invalid("date", "calendar",
            String.format(Locale.ROOT, "%04d-%02d-%02d is not a valid date", year, month, day));
    }

    /** Analiza "YYYY-MM-DD". */
    public static Date parse(String s) {
        if (FORMAT.matcher(s).matches()) {
            try {
                return new Date(LocalDate.of(Integer.parseInt(s, 0, 4, 10), Integer.parseInt(s, 5, 7, 10),
                    Integer.parseInt(s, 8, 10, 10)));
            } catch (DateTimeException _) {
                // No es un día de calendario: el error es el de abajo.
            }
        }
        throw Vocab.invalid("date", "format", "expected YYYY-MM-DD, got " + Vocab.quote(s));
    }

    /** La fecha de calendario de un instante en una zona. */
    public static Date of(Instant instant, ZoneId zone) {
        return new Date(LocalDate.ofInstant(instant, zone));
    }

    /** La fecha actual en UTC según el reloj del dominio. */
    public static Date today() {
        return today(ZoneOffset.UTC);
    }

    /** La fecha actual en una zona según el reloj del dominio. */
    public static Date today(ZoneId zone) {
        return of(DomainClock.now(), zone);
    }

    public int year() {
        return value.getYear();
    }

    public Month month() {
        return value.getMonth();
    }

    /** El día del mes. */
    public int day() {
        return value.getDayOfMonth();
    }

    /** El inicio del día en una zona. */
    public Instant toInstant(ZoneId zone) {
        return value.atStartOfDay(zone).toInstant();
    }

    /** La medianoche UTC de la fecha. */
    public Instant toInstant() {
        return toInstant(ZoneOffset.UTC);
    }

    @Override
    public LocalDate baseDate() {
        return value;
    }

    /** La fecha n días después (n puede ser negativo). */
    public Date addDays(int n) {
        return new Date(value.plusDays(n));
    }

    /**
     * La fecha n meses después, ajustando el día al final del mes de destino (2024-01-31 + 1 mes =
     * 2024-02-29), como esperan las reglas contables.
     */
    public Date addMonths(int n) {
        return new Date(value.plusMonths(n));
    }

    /** El día de la semana. */
    public DayOfWeek weekday() {
        return value.getDayOfWeek();
    }

    /** El número de días de ésta a la otra (negativo si la otra es anterior). */
    public long daysUntil(Date other) {
        return ChronoUnit.DAYS.between(value, other.value);
    }

    @Override
    public int compareTo(Date other) {
        return value.compareTo(other.value);
    }

    /** Dice si es anterior a la otra. */
    public boolean before(Date other) {
        return value.isBefore(other.value);
    }

    /** Dice si es posterior a la otra. */
    public boolean after(Date other) {
        return value.isAfter(other.value);
    }

    /** Devuelve "YYYY-MM-DD". */
    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", value.getYear(), value.getMonthValue(),
            value.getDayOfMonth());
    }
}
