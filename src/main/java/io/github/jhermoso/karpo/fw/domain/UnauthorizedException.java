package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/** Quien llama no está autenticado ({@code ErrUnauthorized} de Go). */
public non-sealed class UnauthorizedException extends DomainException {

    private static final String SENTINEL = "unauthorized";

    /** El centinela desnudo. */
    public UnauthorizedException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle: {@code unauthorized: detalle}. */
    public UnauthorizedException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
