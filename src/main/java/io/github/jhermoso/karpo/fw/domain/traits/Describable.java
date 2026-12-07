package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Description;
import java.util.Optional;

/** Lo implementan los agregados con una descripción. */
public interface Describable {

    /** La descripción, si la tiene. */
    Optional<Description> description();
}
