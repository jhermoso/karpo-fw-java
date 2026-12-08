package io.github.jhermoso.karpo.fw.internal;

import java.util.Objects;

/**
 * Validador de sintaxis JSON con el mismo veredicto que {@code json.Valid} de Go: la gramática de
 * RFC 8259 y el límite de anidamiento de {@code encoding/json} (10.000 niveles). Escrito desde la
 * especificación; lo fija la tabla {@code json-valid-go.tsv}.
 */
public final class GoJson {

    /** Niveles de anidamiento que admite {@code encoding/json}. */
    private static final int MAX_DEPTH = 10_000;

    private GoJson() {
    }

    /** ¿Es {@code s} exactamente un valor JSON, con espacios opcionales alrededor? */
    public static boolean isValid(String s) {
        Objects.requireNonNull(s, "s");
        Scanner scanner = new Scanner(s);
        return scanner.document();
    }

    private static final class Scanner {

        private final String s;
        private int i;

        Scanner(String s) {
            this.s = s;
        }

        boolean document() {
            if (!value()) {
                return false;
            }
            skipSpace();
            return i == s.length();
        }

        /**
         * Un valor. Los contenedores se recorren con una pila explícita (un bit por nivel: objeto o
         * array) para que la profundidad no dependa de la pila del hilo.
         */
        private boolean value() {
            boolean[] isObject = new boolean[16];
            int depth = 0;
            while (true) {
                // Aquí se espera un valor.
                skipSpace();
                if (i >= s.length()) {
                    return false;
                }
                char c = s.charAt(i);
                boolean opened = false;
                if (c == '{' || c == '[') {
                    i++;
                    if (depth == MAX_DEPTH) {
                        return false;
                    }
                    if (depth == isObject.length) {
                        isObject = java.util.Arrays.copyOf(isObject, depth * 2);
                    }
                    isObject[depth++] = c == '{';
                    skipSpace();
                    if (i < s.length() && s.charAt(i) == (c == '{' ? '}' : ']')) {
                        i++;
                        depth--;
                    } else {
                        opened = true;
                    }
                } else if (!scalar(c)) {
                    return false;
                }
                if (opened) {
                    if (isObject[depth - 1] && !key()) {
                        return false;
                    }
                    continue;
                }
                // Se acaba de cerrar un valor: se cierran contenedores o se pasa al siguiente elemento.
                while (true) {
                    if (depth == 0) {
                        return true;
                    }
                    skipSpace();
                    if (i >= s.length()) {
                        return false;
                    }
                    char d = s.charAt(i++);
                    boolean object = isObject[depth - 1];
                    if (d == ',') {
                        if (object && !key()) {
                            return false;
                        }
                        break;
                    }
                    if (d != (object ? '}' : ']')) {
                        return false;
                    }
                    depth--;
                }
            }
        }

        /** Una clave de objeto y sus dos puntos. */
        private boolean key() {
            skipSpace();
            if (i >= s.length() || s.charAt(i) != '"' || !string()) {
                return false;
            }
            skipSpace();
            if (i >= s.length() || s.charAt(i) != ':') {
                return false;
            }
            i++;
            return true;
        }

        private boolean scalar(char c) {
            return switch (c) {
                case '"' -> string();
                case 't' -> literal("true");
                case 'f' -> literal("false");
                case 'n' -> literal("null");
                default -> number();
            };
        }

        private boolean literal(String word) {
            if (!s.startsWith(word, i)) {
                return false;
            }
            i += word.length();
            return true;
        }

        private boolean string() {
            i++; // la comilla de apertura
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return true;
                }
                if (c < 0x20) {
                    return false;
                }
                if (c == '\\') {
                    if (i >= s.length()) {
                        return false;
                    }
                    char e = s.charAt(i++);
                    if (e == 'u') {
                        if (i + 4 > s.length()) {
                            return false;
                        }
                        for (int k = 0; k < 4; k++) {
                            if (Character.digit(s.charAt(i + k), 16) < 0 || s.charAt(i + k) > 'f') {
                                return false;
                            }
                        }
                        i += 4;
                    } else if ("\"\\/bfnrt".indexOf(e) < 0) {
                        return false;
                    }
                }
            }
            return false;
        }

        private boolean number() {
            if (s.charAt(i) == '-') { // quien llama garantiza que hay un carácter
                i++;
            }
            if (i >= s.length()) {
                return false;
            }
            char first = s.charAt(i);
            if (first == '0') {
                i++;
            } else if (first >= '1' && first <= '9') {
                digits();
            } else {
                return false;
            }
            if (i < s.length() && s.charAt(i) == '.') {
                i++;
                if (!digits()) {
                    return false;
                }
            }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
                i++;
                if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
                    i++;
                }
                return digits();
            }
            return true;
        }

        /** Consume dígitos ASCII; dice si había al menos uno. */
        private boolean digits() {
            int start = i;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
            }
            return i > start;
        }

        private void skipSpace() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c != ' ' && c != '\t' && c != '\r' && c != '\n') {
                    return;
                }
                i++;
            }
        }
    }
}
