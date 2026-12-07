package io.github.jhermoso.karpo.fw.domain.vocab;

/** Un texto descriptivo corto (1 a 200 caracteres, espacios simples, sin caracteres de control). */
public record Description(String value) {

    /** La longitud máxima de una descripción, en caracteres. */
    public static final int MAX_LENGTH = 200;

    /** Valida y normaliza una descripción. */
    public Description {
        value = Vocab.freeText(value, "description", MAX_LENGTH);
    }

    /** Valida y normaliza una descripción. */
    public static Description of(String s) {
        return new Description(s);
    }

    /** El texto. */
    @Override
    public String toString() {
        return value;
    }
}
