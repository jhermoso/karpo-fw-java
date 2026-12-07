package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.nio.charset.StandardCharsets;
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

    /**
     * La cadena vista byte a byte: cada {@code char} del resultado es un byte de su UTF-8. Los
     * algoritmos de Go miden y trocean por bytes; con esta vista, {@code length()}, {@code charAt}
     * y {@code substring} hacen lo mismo. Una cadena ASCII es su propia vista.
     *
     * <p>Un sustituto suelto (UTF-16 mal formado) no tiene UTF-8 y sale como {@code ?}. Quien llama
     * debe haber rechazado antes la cadena mal formada ({@link GoText#isWellFormed}) o dar por
     * bueno sólo ASCII distinto de {@code ?}, y debe citar en sus mensajes la cadena recibida, no
     * esta vista.
     */
    static String bytes(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x80) {
                return new String(s.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
            }
        }
        return s;
    }

    /**
     * Lo contrario de {@link #bytes}: lee la vista por bytes como UTF-8. Cada byte que no forma
     * parte de una secuencia válida sale como U+FFFD, que es lo que ve Go al recorrer la cadena.
     */
    static String unbytes(String view) {
        StringBuilder out = null;
        for (int i = 0; i < view.length(); ) {
            int b = view.charAt(i);
            if (b < 0x80) {
                if (out != null) {
                    out.append((char) b);
                }
                i++;
                continue;
            }
            if (out == null) {
                out = new StringBuilder().append(view, 0, i);
            }
            int size = sequenceLength(view, i);
            if (size == 0) {
                out.append('\uFFFD');
                i++;
                continue;
            }
            int cp = size == 2 ? b & 0x1F : size == 3 ? b & 0x0F : b & 0x07;
            for (int k = 1; k < size; k++) {
                cp = cp << 6 | view.charAt(i + k) & 0x3F;
            }
            out.appendCodePoint(cp);
            i += size;
        }
        return out == null ? view : out.toString();
    }

    /** La longitud de la secuencia UTF-8 válida que empieza en i, o 0 si no hay ninguna. */
    private static int sequenceLength(String view, int i) {
        int b = view.charAt(i);
        int size;
        int lo = 0x80;
        int hi = 0xBF;
        if (b >= 0xC2 && b <= 0xDF) {
            size = 2;
        } else if (b >= 0xE0 && b <= 0xEF) {
            size = 3;
            if (b == 0xE0) {
                lo = 0xA0; // sin formas sobrelargas
            } else if (b == 0xED) {
                hi = 0x9F; // sin mitades de par subrogado
            }
        } else if (b >= 0xF0 && b <= 0xF4) {
            size = 4;
            if (b == 0xF0) {
                lo = 0x90; // sin formas sobrelargas
            } else if (b == 0xF4) {
                hi = 0x8F; // hasta U+10FFFF
            }
        } else {
            return 0;
        }
        if (i + size > view.length()) {
            return 0;
        }
        int second = view.charAt(i + 1);
        if (second < lo || second > hi) {
            return 0;
        }
        for (int k = 2; k < size; k++) {
            int c = view.charAt(i + k);
            if (c < 0x80 || c > 0xBF) {
                return 0;
            }
        }
        return size;
    }

    /** Dice si s no está vacía y sólo tiene mayúsculas ASCII. */
    static boolean letters(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'A' || c > 'Z') {
                return false;
            }
        }
        return !s.isEmpty();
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
