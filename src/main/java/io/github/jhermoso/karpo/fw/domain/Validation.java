package io.github.jhermoso.karpo.fw.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Acumula errores de campo para que los constructores informen de todos los problemas a la vez.
 * Es mutable y no es segura entre hilos: se crea, se usa y se descarta dentro de una operación.
 *
 * <pre>{@code
 * Validation v = new Validation();
 * v.require(!name.isEmpty(), "name", "required", "name is required");
 * v.throwIfInvalid();
 * }</pre>
 */
public final class Validation {

    private final List<FieldError> errors = new ArrayList<>();

    /** Una validación sin errores (el valor cero de Go). */
    public Validation() {
    }

    /** Registra un error de campo. */
    public void add(String field, String code, String message) {
        errors.add(new FieldError(field, code, message));
    }

    /** Registra un error de campo cuando {@code ok} es falso. Devuelve {@code ok} para encadenarlo en condiciones. */
    public boolean require(boolean ok, String field, String code, String message) {
        if (!ok) {
            add(field, code, message);
        }
        return ok;
    }

    /**
     * Absorbe {@code error}. Una {@link ValidationException} con errores de campo se aplana, con
     * cada campo precedido de {@code prefix} y un punto si {@code prefix} no está vacío. Cualquier
     * otra excepción, incluida una {@code ValidationException} sin errores de campo, se registra
     * bajo {@code prefix} con el código {@code invalid} y su mensaje.
     */
    public void merge(String prefix, Exception error) {
        Objects.requireNonNull(prefix, "prefix");
        Objects.requireNonNull(error, "error");
        if (error instanceof ValidationException ve && !ve.errors().isEmpty()) {
            for (FieldError fe : ve.errors()) {
                String field = prefix.isEmpty() ? fe.field() : prefix + "." + fe.field();
                errors.add(new FieldError(field, fe.code(), fe.message()));
            }
            return;
        }
        String message = error.getMessage();
        add(prefix, "invalid", message != null ? message : error.toString());
    }

    /**
     * Ejecuta {@code action} y devuelve su resultado. Si lanza una {@link DomainException}, la
     * absorbe con {@link #merge} bajo {@code prefix} y devuelve vacío; cualquier otra excepción
     * sale tal cual. Es la forma Java de {@code x, err := NewX(...); v.Merge("x", err)}.
     */
    public <T> Optional<T> attempt(String prefix, Supplier<T> action) {
        Objects.requireNonNull(prefix, "prefix");
        try {
            return Optional.of(action.get());
        } catch (DomainException e) {
            merge(prefix, e);
            return Optional.empty();
        }
    }

    /** Dice si se ha registrado algún error. */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** Una {@link ValidationException} con los errores acumulados, o vacío si no hay ninguno. */
    public Optional<ValidationException> error() {
        return errors.isEmpty() ? Optional.empty() : Optional.of(new ValidationException(errors));
    }

    /** Lanza la {@link ValidationException} con los errores acumulados, si hay alguno. */
    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
