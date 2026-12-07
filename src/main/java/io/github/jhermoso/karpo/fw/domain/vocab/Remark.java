package io.github.jhermoso.karpo.fw.domain.vocab;

/** Un comentario libre (1 a 1000 caracteres). No hay texto por defecto: sin observación, no hay valor. */
public record Remark(String value) {

    /** La longitud máxima de una observación, en caracteres. */
    public static final int MAX_LENGTH = 1000;

    /** Valida y normaliza una observación. */
    public Remark {
        value = Vocab.freeText(value, "remark", MAX_LENGTH);
    }

    /** Valida y normaliza una observación. */
    public static Remark of(String s) {
        return new Remark(s);
    }

    /** El texto. */
    @Override
    public String toString() {
        return value;
    }
}
