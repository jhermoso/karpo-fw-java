package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;
import java.util.Optional;

/** La operación pedida rompería un invariante de negocio ({@code ErrRuleViolation} y {@code RuleViolationError} de Go). */
public non-sealed class RuleViolationException extends DomainException {

    private static final String SENTINEL = "business rule violated";

    private final String code;
    private final String message;

    /** El centinela desnudo. */
    public RuleViolationException() {
        super(SENTINEL);
        this.code = null;
        this.message = null;
    }

    /** El centinela con un detalle: {@code business rule violated: detalle}. */
    public RuleViolationException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
        this.code = null;
        this.message = null;
    }

    /** La regla {@code code}, rota por lo que explica {@code message} ({@code Violation} de Go). */
    public RuleViolationException(String code, String message) {
        super(Objects.requireNonNull(code, "code") + ": " + Objects.requireNonNull(message, "message"));
        this.code = code;
        this.message = message;
    }

    /** El código estable de la regla, si la excepción se construyó con datos. */
    public Optional<String> code() {
        return Optional.ofNullable(code);
    }

    /**
     * La explicación de la regla rota, si la excepción se construyó con datos. Es el campo
     * {@code Message} de Go; {@link #getMessage()} es {@code código: explicación}.
     */
    public Optional<String> message() {
        return Optional.ofNullable(message);
    }
}
