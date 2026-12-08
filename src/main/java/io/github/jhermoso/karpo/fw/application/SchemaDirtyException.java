package io.github.jhermoso.karpo.fw.application;

import java.util.Objects;

/** Una migración quedó a medias: hace falta intervención manual. */
public final class SchemaDirtyException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final String SENTINEL = "schema dirty";

    /** El centinela desnudo. */
    public SchemaDirtyException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle. */
    public SchemaDirtyException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
