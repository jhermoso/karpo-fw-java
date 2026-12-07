package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;

/** Lo implementan los agregados con vigencia. */
public interface Temporal {

    /** El periodo de vigencia. */
    ValidPeriod validPeriod();
}
