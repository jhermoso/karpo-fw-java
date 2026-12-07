package io.github.jhermoso.karpo.fw.domain;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Los datos de entrada no cumplen las reglas de campo ({@code ErrValidation} y
 * {@code ValidationError} de Go). Con datos agrupa un error por campo (patrón notificación).
 */
public non-sealed class ValidationException extends DomainException {

    private static final String SENTINEL = "validation failed";

    private final List<FieldError> errors;

    /** El centinela desnudo, sin errores de campo. */
    public ValidationException() {
        super(SENTINEL);
        this.errors = List.of();
    }

    /** El centinela con un detalle, sin errores de campo: {@code validation failed: detalle}. */
    public ValidationException(String detail) {
        super(SENTINEL + ": " + Objects.requireNonNull(detail, "detail"));
        this.errors = List.of();
    }

    /**
     * Uno o más errores de campo.
     *
     * @throws IllegalArgumentException si la lista está vacía (sin errores de campo se usa el
     *     constructor sin argumentos)
     */
    public ValidationException(List<FieldError> errors) {
        super(describe(errors));
        this.errors = List.copyOf(errors);
    }

    private static String describe(List<FieldError> errors) {
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("a validation exception with data needs at least one field error");
        }
        return errors.stream()
            .map(fe -> fe.field() + ": " + fe.message())
            .collect(Collectors.joining("; ", SENTINEL + ": ", ""));
    }

    /** Los errores de campo, en el orden en que se registraron. Vacía si la excepción no lleva datos. */
    public List<FieldError> errors() {
        return errors;
    }
}
