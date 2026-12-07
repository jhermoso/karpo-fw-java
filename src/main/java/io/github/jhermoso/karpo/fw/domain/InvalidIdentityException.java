package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/** Un identificador es nulo o está mal formado ({@code ErrInvalidIdentity} de Go). */
public non-sealed class InvalidIdentityException extends DomainException {

    private static final String SENTINEL = "invalid identity";

    /** El centinela desnudo. */
    public InvalidIdentityException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle: {@code invalid identity: detalle}. */
    public InvalidIdentityException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
