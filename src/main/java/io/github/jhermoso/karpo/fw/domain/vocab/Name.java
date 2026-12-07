package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.List;
import java.util.Set;

/**
 * Un nombre legible (de una entrada de catálogo, un rol, un producto...). Su identidad es su texto:
 * el uso de mayúsculas es presentación, no parte del valor (véase {@link #capitalizeWords} para la
 * regla de presentación común). Los espacios internos se colapsan.
 */
public record Name(String value) {

    /** La longitud máxima de un nombre, en caracteres. */
    public static final int MAX_LENGTH = 200;

    /** Se quedan en minúsculas dentro de un nombre capitalizado ("Juan de la Fuente"). */
    private static final Set<String> PARTICLES = Set.of(
        "de", "del", "la", "las", "los", "y", "e", "da", "das", "do", "dos", "van", "von", "der", "di");

    /**
     * Valida y normaliza un nombre: recortado, con espacios simples, de 1 a {@link #MAX_LENGTH}
     * caracteres y sin caracteres de control.
     */
    public Name {
        String n = GoText.collapseSpaces(value);
        if (n.isEmpty()) {
            throw Vocab.invalid("name", "required", "name is required");
        }
        if (GoText.runeCount(n) > MAX_LENGTH) {
            throw Vocab.invalid("name", "length", "name must have at most 200 characters");
        }
        if (GoText.containsControl(n)) {
            throw Vocab.invalid("name", "format", "name must not contain control characters");
        }
        value = n;
    }

    /** Valida y normaliza un nombre. */
    public static Name of(String s) {
        return new Name(s);
    }

    /** Compara sin distinguir mayúsculas. */
    public boolean equalFold(Name other) {
        return GoText.equalFold(value, other.value);
    }

    /** El nombre. */
    @Override
    public String toString() {
        return value;
    }

    /**
     * Pone en mayúscula la primera letra de cada palabra, deja en minúsculas las partículas de los
     * nombres de persona y de lugar (salvo al principio) y conserva el resto de cada palabra tal
     * como está escrito, para no estropear "McDonald" u "O'Neill". Las palabras escritas enteras en
     * mayúsculas o en minúsculas se normalizan ("JUAN" → "Juan").
     */
    public static String capitalizeWords(String s) {
        List<String> words = GoText.fields(s);
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i);
            String lower = GoText.toLower(w);
            if (i > 0) {
                out.append(' ');
                if (PARTICLES.contains(lower)) {
                    out.append(lower);
                    continue;
                }
            }
            if (w.equals(lower) || w.equals(GoText.toUpper(w))) {
                w = lower;
            }
            int first = w.codePointAt(0);
            out.appendCodePoint(Character.toUpperCase(first)).append(w, Character.charCount(first), w.length());
        }
        return out.toString();
    }
}
