package io.github.jhermoso.karpo.fw.application;

import java.util.Objects;

/** El esquema de la base de datos es más viejo que el código. */
public final class SchemaOutdatedException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final String SENTINEL = "schema outdated";

    /** El centinela desnudo. */
    public SchemaOutdatedException() {
        super(SENTINEL);
    }

    /** El centinela con un detalle. */
    public SchemaOutdatedException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
    }
}
