package io.github.jhermoso.karpo.fw.application;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** El estado de una migración del esquema. */
public enum MigrationState {
    /** Declarada por el código, no aplicada. */
    PENDING("pending"),
    /** Aplicada con el mismo checksum. */
    APPLIED("applied"),
    /** Empezada pero no terminada. */
    DIRTY("dirty"),
    /** Aplicada, pero sus sentencias cambiaron después. */
    MODIFIED("modified"),
    /** Aplicada en la base de datos y desconocida para este código. */
    UNKNOWN("unknown");

    private final String text;

    MigrationState(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** @throws IllegalArgumentException si el texto no es ninguno de los declarados */
    @JsonCreator
    public static MigrationState parse(String text) {
        for (MigrationState v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        throw new IllegalArgumentException("unknown migration state: " + text);
    }
}
