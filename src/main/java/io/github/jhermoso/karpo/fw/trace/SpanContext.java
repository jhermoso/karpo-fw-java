package io.github.jhermoso.karpo.fw.trace;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;

/**
 * La identidad de un span: la traza a la que pertenece, su propio id y si está muestreado.
 *
 * @param traceId 32 dígitos hexadecimales en minúscula
 * @param spanId 16 dígitos hexadecimales en minúscula
 * @param sampled si el span se graba y se exporta
 */
public record SpanContext(String traceId, String spanId, boolean sampled) {

    private static final String ZERO_TRACE = "0".repeat(32);
    private static final String ZERO_SPAN = "0".repeat(16);

    /** El contexto vacío (todo ceros): no es válido. */
    public static final SpanContext NONE = new SpanContext(ZERO_TRACE, ZERO_SPAN, false);

    public SpanContext {
        Objects.requireNonNull(traceId, "traceId");
        Objects.requireNonNull(spanId, "spanId");
        if (traceId.length() != 32 || !lowerHex(traceId)) {
            throw new IllegalArgumentException("a trace id is 32 lowercase hexadecimal digits");
        }
        if (spanId.length() != 16 || !lowerHex(spanId)) {
            throw new IllegalArgumentException("a span id is 16 lowercase hexadecimal digits");
        }
    }

    /** Válido si ni la traza ni el span son todo ceros. */
    public boolean isValid() {
        return !traceId.equals(ZERO_TRACE) && !spanId.equals(ZERO_SPAN);
    }

    /** La cabecera W3C {@code traceparent}; vacío si el contexto no es válido. */
    public Optional<String> traceParent() {
        if (!isValid()) {
            return Optional.empty();
        }
        return Optional.of("00-" + traceId + "-" + spanId + "-" + (sampled ? "01" : "00"));
    }

    /** Analiza una cabecera {@code traceparent}; vacío si no es válida. */
    public static Optional<SpanContext> parseTraceParent(String header) {
        String h = GoText.trimSpace(Objects.requireNonNull(header, "header"));
        if (h.length() < 55 || h.charAt(2) != '-' || h.charAt(35) != '-' || h.charAt(52) != '-') {
            return Optional.empty();
        }
        String version = h.substring(0, 2);
        if (!lowerHex(version) || version.equals("ff")) {
            return Optional.empty();
        }
        // La versión 00 mide exactamente 55; una posterior puede traer más campos tras otro guion.
        if (h.length() > 55 && (version.equals("00") || h.charAt(55) != '-')) {
            return Optional.empty();
        }
        String trace = h.substring(3, 35);
        String span = h.substring(36, 52);
        String flags = h.substring(53, 55);
        if (!lowerHex(trace) || !lowerHex(span) || !lowerHex(flags)) {
            return Optional.empty();
        }
        SpanContext sc = new SpanContext(trace, span, (Character.digit(flags.charAt(1), 16) & 1) == 1);
        return sc.isValid() ? Optional.of(sc) : Optional.empty();
    }

    private static boolean lowerHex(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) {
                return false;
            }
        }
        return true;
    }
}
