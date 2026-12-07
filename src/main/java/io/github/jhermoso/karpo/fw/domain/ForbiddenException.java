package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/** Quien llama está autenticado pero no puede hacer la operación ({@code ErrForbidden} de Go). */
public non-sealed class ForbiddenException extends DomainException {

    private static final String SENTINEL = "forbidden";

    /** El centinela desnudo. */
    public ForbiddenException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle: {@code forbidden: detalle}. */
    public ForbiddenException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
