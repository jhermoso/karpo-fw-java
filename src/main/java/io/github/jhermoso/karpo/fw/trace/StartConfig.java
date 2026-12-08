package io.github.jhermoso.karpo.fw.trace;

import java.util.Objects;
import java.util.Optional;

/**
 * Las opciones con que empieza un span (las {@code StartOption} de Go).
 *
 * @param kind el papel del span
 * @param remoteParent el padre que llegó de otro proceso, si lo hay
 * @param newRoot si empieza una traza nueva aunque haya padre
 */
public record StartConfig(Kind kind, Optional<SpanContext> remoteParent, boolean newRoot) {

    /** Span interno, sin padre remoto, dentro de la traza en curso. */
    public static final StartConfig DEFAULTS = new StartConfig(Kind.INTERNAL, Optional.empty(), false);

    public StartConfig {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(remoteParent, "remoteParent");
    }

    public StartConfig withKind(Kind kind) {
        return new StartConfig(kind, remoteParent, newRoot);
    }

    public StartConfig withRemoteParent(SpanContext parent) {
        return new StartConfig(kind, Optional.of(parent), newRoot);
    }

    public StartConfig withNewRoot() {
        return new StartConfig(kind, remoteParent, true);
    }
}
