package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.internal.GoFloat;
import io.github.jhermoso.karpo.fw.log.Level;
import java.time.Duration;
import java.time.Instant;

/**
 * Una línea JSON por registro: un objeto con {@code time}, {@code level}, {@code msg} y después
 * cada atributo como clave de primer nivel, en su orden. La forma es la del {@code JSONHandler} de
 * {@code slog} (la fija {@code slog-json-go.tsv}).
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; cada línea se escribe entera, con un solo
 * {@code append}.
 */
public final class JsonHandler extends Lines {

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    public JsonHandler(Appendable out, Level min) {
        super(out, min);
    }

    @Override
    String line(Record r) {
        StringBuilder b = new StringBuilder(128);
        b.append("{\"time\":\"").append(nanos(r.time())).append("\",\"level\":\"").append(r.level().name())
                .append("\",\"msg\":");
        string(b, r.message());
        for (Attr a : r.attrs()) {
            b.append(',');
            string(b, a.key());
            b.append(':');
            value(b, a.value());
        }
        return b.append("}\n").toString();
    }

    private static void value(StringBuilder b, Object v) {
        switch (v) {
            case null -> b.append("null");
            case String s -> string(b, s);
            case Boolean x -> b.append(x.booleanValue());
            case Byte x -> b.append(x.longValue());
            case Short x -> b.append(x.longValue());
            case Integer x -> b.append(x.longValue());
            case Long x -> b.append(x.longValue());
            case Double x -> number(b, x);
            case Float x -> number(b, x.doubleValue());
            case Instant t -> string(b, nanos(t));
            case Duration d -> b.append(nanos(d));
            case Throwable t -> string(b, message(t));
            default -> string(b, String.valueOf(v));
        }
    }

    private static void number(StringBuilder b, double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            // JSON no tiene no finitos: slog escribe su fallo como texto
            string(b, "!ERROR:json: unsupported value: " + GoFloat.format(v));
        } else {
            b.append(GoFloat.json(v));
        }
    }

    /** Una cadena JSON (RFC 8259), con los mismos escapes que slog: sin escapar HTML. */
    private static void string(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    boolean lone = Character.isSurrogate(c) && !pairedAt(s, i);
                    if (lone) {
                        b.append("\\ufffd");
                    } else if (c < 0x20 || c == 0x2028 || c == 0x2029) {
                        b.append("\\u").append(HEX[c >> 12]).append(HEX[c >> 8 & 0xF]).append(HEX[c >> 4 & 0xF])
                                .append(HEX[c & 0xF]);
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        b.append('"');
    }

    /** Dice si el sustituto en {@code i} forma pareja con su vecino. */
    private static boolean pairedAt(String s, int i) {
        char c = s.charAt(i);
        if (Character.isHighSurrogate(c)) {
            return i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1));
        }
        return i > 0 && Character.isHighSurrogate(s.charAt(i - 1));
    }
}
