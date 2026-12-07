package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Remark;
import java.util.Optional;

/** Lo implementan los agregados con una observación libre. */
public interface Commentable {

    /** La observación, si la tiene. */
    Optional<Remark> remark();
}
