package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;

/** Lo implementan las reglas que proceden de una normativa y se aplican durante un periodo. */
public interface Regulated {

    /** La normativa de la que procede. */
    RegulationSource regulationSource();

    /** El periodo en que se aplica; la misma firma que {@link Temporal#validPeriod()}. */
    ValidPeriod validPeriod();
}
