package io.github.jhermoso.karpo.fw.domain.spec;

/**
 * Operador de comparación de un nodo {@link Compare}. Los operadores de texto ({@code CONTAINS},
 * {@code STARTS_WITH}, {@code ENDS_WITH}) siguen la intercalación del almacén; los {@code *_FOLD} no
 * distinguen mayúsculas en ninguno. El ordinal no es contrato.
 */
public enum Op {
    EQ("="),
    NE("<>"),
    GT(">"),
    GE(">="),
    LT("<"),
    LE("<="),
    IN("IN"),
    NOT_IN("NOT IN"),
    IS_NULL("IS NULL"),
    IS_NOT_NULL("IS NOT NULL"),
    CONTAINS("CONTAINS"),
    STARTS_WITH("STARTS WITH"),
    ENDS_WITH("ENDS WITH"),
    EQUAL_FOLD("EQUALS IGNORE CASE"),
    CONTAINS_FOLD("CONTAINS IGNORE CASE");

    private final String text;

    Op(String text) {
        this.text = text;
    }

    /** El texto del operador, el mismo que escribe Go. */
    public String text() {
        return text;
    }

    @Override
    public String toString() {
        return text;
    }
}
