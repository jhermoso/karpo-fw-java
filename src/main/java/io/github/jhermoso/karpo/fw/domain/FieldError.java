package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/** Un único fallo de validación de un campo. */
public record FieldError(String field, String code, String message) {

    public FieldError {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }
}
