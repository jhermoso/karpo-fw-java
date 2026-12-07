package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Name;

/** Lo implementan los agregados con un nombre legible. */
public interface Named {

    /** El nombre. */
    Name name();
}
