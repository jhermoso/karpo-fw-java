package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;

/** Una etiqueta libre de clasificación, normalizada a minúsculas y con espacios simples. */
public record Tag(String value) {

    /** La longitud máxima de una etiqueta, en caracteres. */
    public static final int MAX_LENGTH = 50;

    /**
     * Valida una etiqueta: de 1 a 50 caracteres, que empieza por una letra o un dígito, seguida de
     * letras, dígitos, espacios, '-', '_' o '.'.
     */
    public Tag {
        String t = GoText.toLower(GoText.collapseSpaces(value));
        if (t.isEmpty()) {
            throw Vocab.invalid("tag", "required", "tag is required");
        }
        if (GoText.runeCount(t) > MAX_LENGTH) {
            throw Vocab.invalid("tag", "length", "tag must have at most 50 characters");
        }
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            boolean ok = Character.isLetter(cp) || Character.isDigit(cp);
            if (i > 0) {
                ok = ok || cp == ' ' || cp == '-' || cp == '_' || cp == '.';
            }
            if (!ok) {
                throw Vocab.invalid("tag", "format", "tag contains invalid characters: " + Vocab.quote(value));
            }
            i += Character.charCount(cp);
        }
        value = t;
    }

    /** Valida una etiqueta. */
    public static Tag of(String s) {
        return new Tag(s);
    }

    /** La etiqueta. */
    @Override
    public String toString() {
        return value;
    }
}
