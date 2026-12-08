package io.github.jhermoso.karpo.fw.application;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** El canal por el que entró una petición. */
public enum Channel {
    WEB("web"),
    MOBILE("mobile"),
    DEVICE("device"),
    API("api");

    private final String text;

    Channel(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** @throws IllegalArgumentException si el texto no es ninguno de los declarados */
    @JsonCreator
    public static Channel parse(String text) {
        for (Channel v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        throw new IllegalArgumentException("unknown channel: " + text);
    }
}
