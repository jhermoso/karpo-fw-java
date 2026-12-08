package io.github.jhermoso.karpo.fw.application.authz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Qué clase de actor hace la petición. */
public enum ActorKind {
    HUMAN("human"),
    SERVICE("service"),
    SYSTEM("system");

    private final String text;

    ActorKind(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** @throws IllegalArgumentException si el texto no es ninguno de los declarados */
    @JsonCreator
    public static ActorKind parse(String text) {
        for (ActorKind v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        throw new IllegalArgumentException("unknown actor kind: " + text);
    }
}
