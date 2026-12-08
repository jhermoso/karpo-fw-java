package io.github.jhermoso.karpo.fw.application;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Lo que una operación hizo con un agregado. */
public enum AuditOperation {
    CREATED("created"),
    UPDATED("updated"),
    DELETED("deleted");

    private final String text;

    AuditOperation(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** @throws IllegalArgumentException si el texto no es ninguno de los declarados */
    @JsonCreator
    public static AuditOperation parse(String text) {
        for (AuditOperation v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        throw new IllegalArgumentException("unknown audit operation: " + text);
    }
}
