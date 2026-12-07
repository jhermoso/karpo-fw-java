package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;

/** El agregado o recurso pedido no existe ({@code ErrNotFound} y {@code NotFoundError} de Go). */
public non-sealed class NotFoundException extends DomainException {

    private static final String SENTINEL = "not found";

    private final String kind;
    private final String id;

    /** El centinela desnudo. */
    public NotFoundException() {
        super(SENTINEL);
        this.kind = null;
        this.id = null;
    }

    /** El centinela con un detalle: {@code not found: detalle}. */
    public NotFoundException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
        this.kind = null;
        this.id = null;
    }

    /** Un agregado de tipo {@code kind} con identidad {@code id} que no existe. */
    public NotFoundException(String kind, Object id) {
        super(Objects.requireNonNull(kind, "kind") + " " + GoText.quote(String.valueOf(Objects.requireNonNull(id, "id")))
            + " not found");
        this.kind = kind;
        this.id = String.valueOf(id);
    }

    /** El tipo de agregado, si la excepción se construyó con datos. */
    public Optional<String> kind() {
        return Optional.ofNullable(kind);
    }

    /** El texto de la identidad, si la excepción se construyó con datos. */
    public Optional<String> id() {
        return Optional.ofNullable(id);
    }
}
