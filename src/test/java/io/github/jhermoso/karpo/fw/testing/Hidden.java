package io.github.jhermoso.karpo.fw.testing;

import com.fasterxml.jackson.annotation.JsonValue;

/** Tipos que no son públicos, vistos desde otro paquete: el códec tiene que poder usarlos igual. */
public final class Hidden {

    private Hidden() {
    }

    record Secret(String text, Mood mood) {
    }

    enum Mood {
        CALM;

        @JsonValue
        private String text() {
            return "calm";
        }
    }

    /** Un valor de un {@code record} con acceso de paquete. */
    public static Object secret(String text) {
        return new Secret(text, Mood.CALM);
    }

    /** La clase de ese {@code record}. */
    public static Class<?> secretType() {
        return Secret.class;
    }
}
