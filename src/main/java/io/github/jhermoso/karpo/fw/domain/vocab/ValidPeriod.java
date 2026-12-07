package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.Validation;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;

/**
 * La vigencia de un hecho: empieza en {@code from} y, si está cerrado, termina en {@code to}.
 *
 * <p>El intervalo es semiabierto, [from, to): un elemento vigente hasta 2025-01-01T00:00Z ya no
 * está vigente en ese instante, así que los periodos consecutivos nunca se solapan. Toda
 * comprobación de «ahora» usa el reloj del dominio, de modo que es determinista en las pruebas.
 *
 * <p>Un periodo puede terminar en el instante en que empieza: [t, t) es el periodo vacío de un
 * hecho que se terminó en el acto, que nunca estuvo en vigor y no se solapa con nada.
 */
public record ValidPeriod(Instant from, Optional<Instant> to) {

    /** Valida que haya inicio y que el fin, si lo hay, no sea anterior. */
    public ValidPeriod {
        Objects.requireNonNull(to, "to");
        Validation v = new Validation();
        if (v.require(from != null, "from", "required", "start is required") && to.isPresent()) {
            v.require(!to.get().isBefore(from), "to", "range", "end must not be before start");
        }
        v.throwIfInvalid();
    }

    /** Un periodo cerrado [from, to). */
    public static ValidPeriod of(Instant from, Instant to) {
        return new ValidPeriod(from, Optional.of(to));
    }

    /** Un periodo abierto que empieza en from. */
    public static ValidPeriod openFrom(Instant from) {
        return new ValidPeriod(from, Optional.empty());
    }

    /** Un periodo abierto que empieza ahora (reloj del dominio). */
    public static ValidPeriod openNow() {
        return openFrom(DomainClock.now());
    }

    /**
     * El periodo que cubre los días civiles completos [first, last] en una zona: desde el inicio
     * de first hasta el inicio del día siguiente a last.
     */
    public static ValidPeriod betweenDates(Date first, Date last, ZoneId zone) {
        if (last.before(first)) {
            throw Vocab.invalid("to", "range", "last day must not be before the first");
        }
        return of(first.toInstant(zone), last.addDays(1).toInstant(zone));
    }

    /** Dice si el periodo no tiene fin. */
    public boolean isOpenEnded() {
        return to.isEmpty();
    }

    /** Dice si el periodo termina en el instante en que empieza: no contiene ningún instante. */
    public boolean isEmpty() {
        return to.isPresent() && !to.get().isAfter(from);
    }

    /** Dice si t está dentro de [from, to). */
    public boolean isActiveAt(Instant t) {
        return !t.isBefore(from) && (to.isEmpty() || t.isBefore(to.get()));
    }

    /** Dice si el periodo está vigente ahora (reloj del dominio). */
    public boolean isActive() {
        return isActiveAt(DomainClock.now());
    }

    /** Dice si el periodo terminó en t o antes. */
    public boolean hasExpiredAt(Instant t) {
        return to.isPresent() && !t.isBefore(to.get());
    }

    /** Dice si el periodo ha terminado (reloj del dominio). */
    public boolean hasExpired() {
        return hasExpiredAt(DomainClock.now());
    }

    /** La duración de un periodo cerrado. */
    public Optional<Duration> duration() {
        return to.map(end -> Duration.between(from, end));
    }

    /** Dice si ambos periodos comparten al menos un instante (un periodo vacío no comparte ninguno). */
    public boolean overlaps(ValidPeriod other) {
        if (isEmpty() || other.isEmpty()) {
            return false;
        }
        boolean startsBeforeOtherEnds = other.to.isEmpty() || from.isBefore(other.to.get());
        boolean otherStartsBeforeEnd = to.isEmpty() || other.from.isBefore(to.get());
        return startsBeforeOtherEnds && otherStartsBeforeEnd;
    }

    /** El periodo que termina en t (t no puede ser anterior al inicio). */
    public ValidPeriod closeAt(Instant t) {
        return of(from, t);
    }
}
