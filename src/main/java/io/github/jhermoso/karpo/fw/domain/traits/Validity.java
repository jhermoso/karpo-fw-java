package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * La vigencia de un agregado sobre un {@link ValidPeriod} semiabierto. Toda comprobación de
 * «ahora» usa el reloj del dominio.
 */
public final class Validity {

    private ValidPeriod period;

    /** Empieza una vigencia con un periodo. */
    public Validity(ValidPeriod period) {
        this.period = Objects.requireNonNull(period, "period");
    }

    /** El periodo. */
    public ValidPeriod validPeriod() {
        return period;
    }

    /** Dice si el agregado está vigente en t. */
    public boolean isValidAt(Instant t) {
        return period.isActiveAt(t);
    }

    /** Dice si el agregado está vigente ahora. */
    public boolean isCurrentlyValid() {
        return period.isActive();
    }

    /** Dice si la vigencia ha terminado. */
    public boolean hasExpired() {
        return period.hasExpired();
    }

    /**
     * Dice si una vigencia cerrada termina dentro de d desde ahora y aún no ha terminado (el
     * «periodo de aviso»).
     */
    public boolean expiresWithin(Duration d) {
        Instant now = DomainClock.now();
        return period.to().filter(end -> end.isAfter(now) && !end.isAfter(now.plus(d))).isPresent();
    }

    /**
     * Cierra la vigencia en t y dice si el final ha cambiado. Lanza una {@code ValidationException}
     * si t es anterior al inicio.
     */
    public boolean expireAt(Instant t) {
        if (period.to().filter(end -> end.equals(t)).isPresent()) {
            return false;
        }
        period = period.closeAt(t);
        return true;
    }

    /** Quita el final de la vigencia (vuelve a quedar abierta). Dice si ha cambiado. */
    public boolean reopen() {
        if (period.isOpenEnded()) {
            return false;
        }
        period = ValidPeriod.openFrom(period.from());
        return true;
    }
}
