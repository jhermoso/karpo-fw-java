package io.github.jhermoso.karpo.fw.trace;

/** El papel de un span en la operación. */
public enum Kind {
    INTERNAL("internal"),
    SERVER("server"),
    CLIENT("client"),
    PRODUCER("producer"),
    CONSUMER("consumer");

    private final String text;

    Kind(String text) {
        this.text = text;
    }

    /** El nombre en minúscula, como lo escribe Go. */
    public String text() {
        return text;
    }
}
