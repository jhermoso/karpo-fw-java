package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.List;
import java.util.Set;

/** Los ayudantes comunes del paquete. */
final class Vocab {

    private Vocab() {
    }

    /** Una {@code ValidationException} con un solo error de campo. */
    static ValidationException invalid(String field, String code, String message) {
        return new ValidationException(List.of(new FieldError(field, code, message)));
    }

    /** Entre comillas dobles y sin escapar nada. */
    static String quote(String s) {
        return "\"" + s + "\"";
    }

    /** Las palabras de una lista separada por espacios. */
    static Set<String> words(String list) {
        return Set.copyOf(GoText.fields(list));
    }

    /** Dice si s no está vacía y sólo tiene mayúsculas ASCII y dígitos. */
    static boolean alnum(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c < 'A' || c > 'Z') && (c < '0' || c > '9')) {
                return false;
            }
        }
        return !s.isEmpty();
    }

    /** Dice si s no está vacía y sólo tiene dígitos ASCII. */
    static boolean digits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !s.isEmpty();
    }

    /**
     * Texto libre: recortado, con espacios simples, de 1 a max caracteres y sin caracteres de
     * control. Los errores nombran el campo.
     */
    static String freeText(String s, String field, int max) {
        String n = GoText.collapseSpaces(s);
        if (n.isEmpty()) {
            throw invalid(field, "required", field + " is required");
        }
        if (GoText.runeCount(n) > max) {
            throw invalid(field, "length", field + " is too long");
        }
        if (GoText.containsControl(n)) {
            throw invalid(field, "format", field + " must not contain control characters");
        }
        return n;
    }
}
