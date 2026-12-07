package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * El origen de una regla regulada (una ley, una circular de un regulador, una política interna) y su
 * ámbito territorial.
 *
 * <p>Necesita un nombre, y una política interna debe estar justificada. Si se dan países, las
 * regiones deben pertenecer a los países indicados.
 */
public record RegulationSource(Name name, Optional<Description> description, List<CountryCode> countries,
                               List<RegionCode> regions, boolean internalPolicy,
                               Optional<Description> justification) {

    public RegulationSource {
        if (name == null) {
            throw Vocab.invalid("name", "required", "regulation source name is required");
        }
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(justification, "justification");
        if (internalPolicy && justification.isEmpty()) {
            throw Vocab.invalid("justification", "required", "an internal policy must be justified");
        }
        countries = List.copyOf(countries);
        regions = List.copyOf(regions);
        for (RegionCode r : regions) {
            if (!countries.isEmpty() && !countries.contains(r.country())) {
                throw Vocab.invalid("regions", "scope", "region " + r + " is outside the listed countries");
            }
        }
    }

    /** Valida un origen sin descripción; {@link #withDescription} la añade. */
    public static RegulationSource of(Name name, List<CountryCode> countries, List<RegionCode> regions,
                                      boolean internalPolicy, Optional<Description> justification) {
        return new RegulationSource(name, Optional.empty(), countries, regions, internalPolicy, justification);
    }

    /** El mismo origen con esa descripción. */
    public RegulationSource withDescription(Description description) {
        return new RegulationSource(name, Optional.of(description), countries, regions, internalPolicy, justification);
    }

    /** Dice si el origen se aplica en un país (sin países = en todas partes). */
    public boolean appliesIn(CountryCode country) {
        return countries.isEmpty() || countries.contains(country);
    }

    /**
     * Dice si el origen se aplica en una región: porque figura expresamente o porque no hay
     * regiones indicadas y el país de la región está cubierto.
     */
    public boolean appliesInRegion(RegionCode region) {
        if (!regions.isEmpty()) {
            return regions.contains(region);
        }
        return appliesIn(region.country());
    }
}
