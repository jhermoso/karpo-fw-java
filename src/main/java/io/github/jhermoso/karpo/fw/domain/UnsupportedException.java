package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/** Un adaptador no puede atender la petición (p. ej. una especificación que no sabe traducir). Los adaptadores deben lanzarla en lugar de degradarse en silencio; no es {@link UnsupportedOperationException}, que no es de dominio ({@code ErrUnsupported} de Go). */
public non-sealed class UnsupportedException extends DomainException {

    private static final String SENTINEL = "unsupported";

    /** El centinela desnudo. */
    public UnsupportedException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle: {@code unsupported: detalle}. */
    public UnsupportedException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
