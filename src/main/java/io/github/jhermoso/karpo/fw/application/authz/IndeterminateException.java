package io.github.jhermoso.karpo.fw.application.authz;

import java.util.Objects;

/** No se pudo saber si la petición está autorizada (por ejemplo, falló el directorio). No es un rechazo. */
public final class IndeterminateException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final String SENTINEL = "authorization indeterminate";

    public IndeterminateException() {
        super(SENTINEL);
    }

    public IndeterminateException(String reason) {
        super(SENTINEL + ": " + Objects.requireNonNull(reason, "reason"));
    }
}
