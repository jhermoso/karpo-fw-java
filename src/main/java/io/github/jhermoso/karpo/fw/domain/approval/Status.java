package io.github.jhermoso.karpo.fw.domain.approval;

import java.util.Objects;

/** El estado de una solicitud. {@link #PENDING} es el único no final. */
public enum Status {
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected"),
    CANCELLED("cancelled");

    private final String text;

    Status(String text) {
        this.text = text;
    }

    /** El texto estable del estado, que es el que se persiste y viaja en JSON. */
    public String text() {
        return text;
    }

    /** ¿El estado ya no admite cambios? ({@code Final} de Go, palabra reservada en Java). */
    public boolean isFinal() {
        return this != PENDING;
    }

    /**
     * El estado cuyo texto es {@code text}.
     *
     * @throws IllegalArgumentException si el texto no es el de ningún estado
     */
    public static Status parse(String text) {
        Objects.requireNonNull(text, "text");
        for (Status s : values()) {
            if (s.text.equals(text)) {
                return s;
            }
        }
        throw new IllegalArgumentException("unknown approval status: " + text);
    }

    @Override
    public String toString() {
        return text;
    }
}
