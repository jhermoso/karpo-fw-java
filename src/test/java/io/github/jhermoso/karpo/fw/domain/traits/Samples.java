package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Valores de ejemplo comunes a las pruebas del paquete. */
final class Samples {

    static final Instant JAN = Instant.parse("2025-01-01T00:00:00Z");

    private Samples() {
    }

    static RegulationSource vatLaw() {
        return RegulationSource.of(
                Name.of("Ley 37/1992 del IVA"), List.of(CountryCode.SPAIN), List.of(), false, Optional.empty());
    }

    static Contract contract() {
        return new Contract(ValidPeriod.openFrom(JAN), vatLaw());
    }
}
