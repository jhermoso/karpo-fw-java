package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.internal.GoFloat;
import io.github.jhermoso.karpo.fw.internal.GoText;
import io.github.jhermoso.karpo.fw.log.Level;
import java.time.Duration;
import java.time.Instant;

/**
 * Una línea de texto por registro: {@code time=… level=INFO msg=… clave=valor}, separados por un
 * espacio. Una clave o un valor van entre comillas cuando están vacíos o llevan un espacio, un
 * {@code =}, unas comillas o un carácter no imprimible. La forma es la del {@code TextHandler} de
 * {@code slog} (la fija {@code slog-text-go.tsv}).
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; cada línea se escribe entera, con un solo
 * {@code append}.
 */
public final class TextHandler extends Lines {

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    public TextHandler(Appendable out, Level min) {
        super(out, min);
    }

    @Override
    String line(Record r) {
        StringBuilder b = new StringBuilder(128);
        b.append("time=").append(millis(r.time())).append(" level=").append(r.level().name()).append(" msg=");
        word(b, r.message());
        for (Attr a : r.attrs()) {
            b.append(' ');
            word(b, a.key());
            b.append('=');
            word(b, text(a.value()));
        }
        return b.append('\n').toString();
    }

    private static String text(Object v) {
        return switch (v) {
            case null -> "<nil>";
            case String s -> s;
            case Double x -> GoFloat.format(x);
            case Float x -> GoFloat.format(x.doubleValue());
            case Instant t -> millis(t);
            case Duration d -> duration(nanos(d));
            case Throwable t -> message(t);
            default -> String.valueOf(v);
        };
    }

    private static void word(StringBuilder b, String s) {
        if (needsQuoting(s)) {
            quote(b, s);
        } else {
            b.append(s);
        }
    }

    private static boolean needsQuoting(String s) {
        if (s.isEmpty()) {
            return true;
        }
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            if (cp < 0x80) {
                if (cp < 0x20 || cp == ' ' || cp == '=' || cp == '"') {
                    return true;
                }
            } else if (GoText.isSpace(cp) || !printable(cp)) {
                return true;
            }
            i += Character.charCount(cp);
        }
        return false;
    }

    /** {@code unicode.IsPrint} fuera de ASCII: letras, marcas, números, puntuación y símbolos. */
    private static boolean printable(int cp) {
        return switch (Character.getType(cp)) {
            case Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
                    Character.MODIFIER_LETTER, Character.OTHER_LETTER, Character.NON_SPACING_MARK,
                    Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK, Character.DECIMAL_DIGIT_NUMBER,
                    Character.LETTER_NUMBER, Character.OTHER_NUMBER, Character.CONNECTOR_PUNCTUATION,
                    Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                    Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                    Character.OTHER_PUNCTUATION, Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL,
                    Character.MODIFIER_SYMBOL, Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    /** {@code strconv.Quote}: lo imprimible tal cual y lo demás con el escape más corto de Go. */
    private static void quote(StringBuilder b, String s) {
        b.append('"');
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            switch (cp) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case 0x07 -> b.append("\\a");
                case '\b' -> b.append("\\b");
                case '\f' -> b.append("\\f");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                case 0x0B -> b.append("\\v");
                default -> escaped(b, cp);
            }
        }
        b.append('"');
    }

    private static void escaped(StringBuilder b, int cp) {
        if (cp < 0x80) {
            if (cp < 0x20 || cp == 0x7F) {
                b.append("\\x").append(HEX[cp >> 4]).append(HEX[cp & 0xF]);
            } else {
                b.append((char) cp);
            }
        } else if (cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE) {
            b.append("\\ufffd"); // un sustituto suelto no es texto: Go escribiría el carácter de reemplazo
        } else if (printable(cp)) {
            b.appendCodePoint(cp);
        } else if (cp < 0x10000) {
            b.append("\\u");
            hex(b, cp, 4);
        } else {
            b.append("\\U");
            hex(b, cp, 8);
        }
    }

    private static void hex(StringBuilder b, int v, int digits) {
        for (int shift = (digits - 1) * 4; shift >= 0; shift -= 4) {
            b.append(HEX[v >> shift & 0xF]);
        }
    }

    /** {@code time.Duration.String}: {@code 1h2m3.5s}, {@code 250ms}, {@code 1.5µs}, {@code 999ns}, {@code 0s}. */
    static String duration(long nanos) {
        if (nanos == 0) {
            return "0s";
        }
        String sign = nanos < 0 ? "-" : "";
        long u = nanos < 0 ? -nanos : nanos; // el mínimo se queda como está: se lee sin signo
        if (Long.compareUnsigned(u, 1_000_000_000L) < 0) {
            if (u < 1_000) {
                return sign + u + "ns";
            }
            return u < 1_000_000 ? sign + fraction(u / 1_000, u % 1_000, 3) + "µs"
                    : sign + fraction(u / 1_000_000, u % 1_000_000, 6) + "ms";
        }
        long whole = Long.divideUnsigned(u, 1_000_000_000L);
        String seconds = fraction(whole % 60, Long.remainderUnsigned(u, 1_000_000_000L), 9) + "s";
        long minutes = whole / 60;
        if (minutes == 0) {
            return sign + seconds;
        }
        String tail = minutes % 60 + "m" + seconds;
        long hours = minutes / 60;
        return hours == 0 ? sign + tail : sign + hours + "h" + tail;
    }

    /** {@code whole}, y detrás de un punto {@code part} con {@code width} cifras y sin ceros finales. */
    private static String fraction(long whole, long part, int width) {
        if (part == 0) {
            return Long.toString(whole);
        }
        StringBuilder digits = new StringBuilder(Long.toString(part));
        while (digits.length() < width) {
            digits.insert(0, '0');
        }
        int end = digits.length();
        while (digits.charAt(end - 1) == '0') {
            end--;
        }
        return whole + "." + digits.substring(0, end);
    }
}
