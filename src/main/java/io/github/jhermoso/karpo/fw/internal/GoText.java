package io.github.jhermoso.karpo.fw.internal;

import java.util.ArrayList;
import java.util.List;

/**
 * Semántica de texto de Go que el JDK no da igual: qué es un espacio, cómo se cambia de caja, cómo
 * se pliega, qué longitud se cuenta y en qué orden van dos cadenas.
 *
 * <p><strong>No es API del framework.</strong> Es pública sólo porque el proyecto no usa módulos y
 * los paquetes del dominio la necesitan; puede cambiar sin aviso.
 *
 * <p>Todo el dominio pasa por aquí para recortar, colapsar, cambiar de caja, medir y ordenar
 * cadenas, de modo que un dato validado en un servicio Go y en uno Java dé el mismo resultado. Las
 * diferencias conocidas (Unicode 17 frente a Unicode 16) están en {@code docs/correspondencias.md}.
 */
public final class GoText {

    private GoText() {
    }

    /** {@code unicode.IsSpace} de Go: exactamente esa lista, que no es la de {@link Character#isWhitespace}. */
    public static boolean isSpace(int cp) {
        return switch (cp) {
            case 0x0009, 0x000A, 0x000B, 0x000C, 0x000D, 0x0020, 0x0085, 0x00A0, 0x1680,
                 0x2028, 0x2029, 0x202F, 0x205F, 0x3000 -> true;
            default -> cp >= 0x2000 && cp <= 0x200A;
        };
    }

    /** {@code strings.TrimSpace}: quita los espacios de Go del principio y del final. */
    public static String trimSpace(String s) {
        // Todos los espacios de Go están en el plano básico: se puede recorrer por char.
        int start = 0;
        int end = s.length();
        while (start < end && isSpace(s.charAt(start))) {
            start++;
        }
        while (end > start && isSpace(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(start, end);
    }

    /** {@code strings.Fields}: los trozos separados por uno o más espacios de Go. */
    public static List<String> fields(String s) {
        List<String> out = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            if (isSpace(s.charAt(i))) {
                if (start >= 0) {
                    out.add(s.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
        }
        if (start >= 0) {
            out.add(s.substring(start));
        }
        return out;
    }

    /** {@code strings.Join(strings.Fields(s), " ")}: recorta y deja un solo espacio entre palabras. */
    public static String collapseSpaces(String s) {
        return String.join(" ", fields(s));
    }

    /** {@code strings.ToUpper}: punto de código a punto de código, sin región ni reglas de varios caracteres. */
    public static String toUpper(String s) {
        StringBuilder b = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> b.appendCodePoint(Character.toUpperCase(cp)));
        return b.toString();
    }

    /** {@code strings.ToLower}: punto de código a punto de código, sin región ni sigma final. */
    public static String toLower(String s) {
        StringBuilder b = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> b.appendCodePoint(Character.toLowerCase(cp)));
        return b.toString();
    }

    /**
     * {@code strings.EqualFold}: igualdad con plegado simple de Unicode, punto de código a punto de
     * código. No es {@link String#equalsIgnoreCase}: la I turca con punto y la i sin punto sólo se
     * igualan a sí mismas.
     */
    public static boolean equalFold(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i);
            int cb = b.codePointAt(j);
            if (!foldEqual(ca, cb)) {
                return false;
            }
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return i == a.length() && j == b.length();
    }

    private static boolean foldEqual(int a, int b) {
        if (a == b) {
            return true;
        }
        if (isTurkishI(a) || isTurkishI(b)) {
            return false;
        }
        if (foldPartner(a) == b) {
            return true;
        }
        return Character.toLowerCase(Character.toUpperCase(a)) == Character.toLowerCase(Character.toUpperCase(b));
    }

    private static boolean isTurkishI(int cp) {
        return cp == 0x0130 || cp == 0x0131;
    }

    /**
     * Los tres pares que la tabla de plegado simple de Unicode iguala y que no cambian con las
     * conversiones simples de caja del JDK. Devuelve la pareja, o -1 si no tiene.
     */
    private static int foldPartner(int cp) {
        return switch (cp) {
            case 0x0390 -> 0x1FD3;
            case 0x1FD3 -> 0x0390;
            case 0x03B0 -> 0x1FE3;
            case 0x1FE3 -> 0x03B0;
            case 0xFB05 -> 0xFB06;
            case 0xFB06 -> 0xFB05;
            default -> -1;
        };
    }

    /**
     * Dice si la cadena es UTF-16 bien formado: no lleva ningún sustituto suelto (U+D800–U+DFFF sin
     * su pareja). Un {@code string} de Go no tiene equivalente exacto; lo más parecido son bytes que
     * no son UTF-8. Una cadena mal formada no se puede escribir en UTF-8 y volver a leer.
     */
    public static boolean isWellFormed(String s) {
        // codePoints() entrega cada sustituto suelto como su propio valor y cada par como un punto suplementario.
        return s.codePoints().noneMatch(cp -> Character.getType(cp) == Character.SURROGATE);
    }

    /** {@code utf8.RuneCountInString}: número de puntos de código. */
    public static int runeCount(String s) {
        return s.codePointCount(0, s.length());
    }

    /** {@code len(s)} de Go: número de bytes en UTF-8, sin crear el array. */
    public static int utf8Length(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            n += utf8Length(cp);
            i += Character.charCount(cp);
        }
        return n;
    }

    /** Bytes que ocupa un punto de código en UTF-8. */
    public static int utf8Length(int cp) {
        if (cp < 0x80) {
            return 1;
        }
        if (cp < 0x800) {
            return 2;
        }
        if (cp < 0x10000) {
            return 3;
        }
        return 4;
    }

    /**
     * Orden por punto de código, que es el orden de bytes de Go ({@code strings.Compare}, {@code <}).
     * No es {@link String#compareTo}, que ordena por unidades UTF-16 y coloca los caracteres
     * suplementarios antes que U+E000–U+FFFF.
     */
    public static int compareCodePoints(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i);
            int cb = b.codePointAt(j);
            if (ca != cb) {
                return Integer.compare(ca, cb);
            }
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    /**
     * El {@code %q} de Go para los casos que el dominio escribe: comillas dobles, con las barras, las
     * comillas y los caracteres de control ASCII escapados. Lo demás se deja tal cual.
     */
    public static String quote(String s) {
        StringBuilder b = new StringBuilder(s.length() + 2);
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> b.append("\\\\");
                case '"' -> b.append("\\\"");
                case 0x07 -> b.append("\\a");
                case '\b' -> b.append("\\b");
                case '\f' -> b.append("\\f");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                case 0x0B -> b.append("\\v");
                default -> {
                    if (c < 0x20 || c == 0x7F) {
                        b.append("\\x").append(HEX[c >> 4]).append(HEX[c & 0xF]);
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        return b.append('"').toString();
    }

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    /** {@code unicode.IsControl}: categoría Cc (U+0000–U+001F y U+007F–U+009F). */
    public static boolean isControl(int cp) {
        return Character.isISOControl(cp);
    }

    /** Dice si la cadena contiene algún carácter de control ({@code strings.ContainsFunc(s, unicode.IsControl)}). */
    public static boolean containsControl(String s) {
        return s.codePoints().anyMatch(GoText::isControl);
    }
}
