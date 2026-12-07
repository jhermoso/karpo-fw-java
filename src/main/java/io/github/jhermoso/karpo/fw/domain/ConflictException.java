package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/** Fallo de concurrencia optimista o identidad duplicada ({@code ErrConflict} y {@code ConflictError} de Go). */
public non-sealed class ConflictException extends DomainException {

    private static final String SENTINEL = "conflict";

    private final String kind;
    private final String id;
    private final OptionalLong expectedVersion;
    private final String reason;

    /** El centinela desnudo. */
    public ConflictException() {
        super(SENTINEL);
        this.kind = null;
        this.id = null;
        this.expectedVersion = OptionalLong.empty();
        this.reason = null;
    }

    /** El centinela con un detalle: {@code conflict: detalle}. */
    public ConflictException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
        this.kind = null;
        this.id = null;
        this.expectedVersion = OptionalLong.empty();
        this.reason = null;
    }

    /** Un conflicto sobre el agregado {@code kind}/{@code id}, del que se esperaba {@code expectedVersion}. */
    public ConflictException(String kind, Object id, long expectedVersion, String reason) {
        super(Objects.requireNonNull(kind, "kind") + " " + GoText.quote(String.valueOf(Objects.requireNonNull(id, "id")))
            + " conflict (expected version " + expectedVersion + "): " + Objects.requireNonNull(reason, "reason"));
        this.kind = kind;
        this.id = String.valueOf(id);
        this.expectedVersion = OptionalLong.of(expectedVersion);
        this.reason = reason;
    }

    /** El tipo de agregado, si la excepción se construyó con datos. */
    public Optional<String> kind() {
        return Optional.ofNullable(kind);
    }

    /** El texto de la identidad, si la excepción se construyó con datos. */
    public Optional<String> id() {
        return Optional.ofNullable(id);
    }

    /** La versión que se esperaba encontrar, si la excepción se construyó con datos. */
    public OptionalLong expectedVersion() {
        return expectedVersion;
    }

    /** El motivo, si la excepción se construyó con datos. */
    public Optional<String> reason() {
        return Optional.ofNullable(reason);
    }
}
