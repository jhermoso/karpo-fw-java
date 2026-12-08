package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

/** Qué día es para una empresa: depende de su zona horaria. */
@FunctionalInterface
public interface CompanyToday {

    /** El día de la empresa en el instante {@code at}. */
    Date dateOf(Context ctx, UUID company, Instant at);

    /** El día de la empresa en {@code at}; sin fuente, el día en UTC. */
    static Date dateOf(Context ctx, Optional<CompanyToday> source, UUID company, Instant at) {
        if (source.isEmpty()) {
            return Date.of(at, ZoneOffset.UTC);
        }
        return source.get().dateOf(ctx, company, at);
    }

    /** El día de hoy de la empresa, según el reloj del dominio. */
    static Date todayOf(Context ctx, Optional<CompanyToday> source, UUID company) {
        return dateOf(ctx, source, company, DomainClock.now());
    }

    /** {@code date} si viene; si no, el día de hoy de la empresa. */
    static Date orToday(Context ctx, Optional<CompanyToday> source, UUID company, Optional<Date> date) {
        return date.isPresent() ? date.get() : todayOf(ctx, source, company);
    }
}
