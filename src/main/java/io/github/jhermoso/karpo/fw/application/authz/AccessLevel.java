package io.github.jhermoso.karpo.fw.application.authz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** El nivel de acceso de una concesión sobre una organización. */
public enum AccessLevel {
    FULL("Full"),
    READ_ONLY("ReadOnly"),
    RESTRICTED("Restricted");

    private final String text;

    AccessLevel(String text) {
        this.text = text;
    }

    /** El texto con que viaja y se guarda. */
    @JsonValue
    public String text() {
        return text;
    }

    /** El nivel de ese texto; cualquier texto desconocido es {@link #RESTRICTED}. Nunca falla. */
    @JsonCreator
    public static AccessLevel parse(String text) {
        for (AccessLevel v : values()) {
            if (v.text.equals(text)) {
                return v;
            }
        }
        return RESTRICTED;
    }

    /** Sólo el acceso completo permite escribir. */
    public boolean canWrite() {
        return this == FULL;
    }
}
