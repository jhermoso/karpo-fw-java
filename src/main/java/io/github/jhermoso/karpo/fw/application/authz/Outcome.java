package io.github.jhermoso.karpo.fw.application.authz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** El resultado de resolver una autorización. */
public enum Outcome {
    ALLOW("allow"),
    DENY("deny"),
    INDETERMINATE("indeterminate");

    private final String text;

    Outcome(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** @throws IllegalArgumentException si el texto no es ninguno de los declarados */
    @JsonCreator
    public static Outcome parse(String text) {
        for (Outcome v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        throw new IllegalArgumentException("unknown authorization outcome: " + text);
    }
}
