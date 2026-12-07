package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Las operaciones con decimales del lenguaje común. El decimal es {@link BigDecimal}; su escala no
 * es parte del valor, así que el texto se obtiene siempre con estas funciones (nunca con
 * {@code BigDecimal.toString()}), la igualdad con {@link #equal} (nunca con {@code equals}) y la
 * división con {@link #divide} (nunca sin escala).
 */
public final class Decimals {

    /** Los decimales que conserva una división. */
    public static final int DIVISION_PRECISION = 16;

    /**
     * La única forma que se admite: sin exponente. Con exponente, "1e100000000" cabe en una
     * petición y obliga a cada comparación a construir un entero de cien millones de cifras.
     */
    private static final Pattern PLAIN = Pattern.compile("[+-]?([0-9]+(\\.[0-9]*)?|\\.[0-9]+)");

    private Decimals() {
    }

    /** Analiza un decimal escrito con '.' como separador decimal ("1234.56"), sin exponente. */
    public static BigDecimal parse(String s) {
        String t = GoText.trimSpace(s);
        if (!PLAIN.matcher(t).matches()) {
            throw Vocab.invalid("", "decimal", "invalid decimal number " + Vocab.quote(t));
        }
        return new BigDecimal(t);
    }

    /** El texto canónico: sin exponente y sin ceros sobrantes ("12.5", "1000", "0"). */
    public static String toPlain(BigDecimal d) {
        return d.stripTrailingZeros().toPlainString();
    }

    /** El texto con exactamente places decimales, redondeando con el medio alejándose de cero. */
    public static String toFixed(BigDecimal d, int places) {
        return round(d, places).toPlainString();
    }

    /**
     * Escribe d con punto, con todos sus decimales significativos y al menos minPlaces (sin ceros
     * sobrantes): con 2, 7.3750 da "7.375", 5 da "5.00" y 19.9990 da "19.999".
     */
    public static String stringMinPlaces(BigDecimal d, int minPlaces) {
        int places = Math.max(d.stripTrailingZeros().scale(), 0);
        return toFixed(d, Math.max(places, minPlaces));
    }

    /** Redondea a places decimales, con el medio alejándose de cero. */
    public static BigDecimal round(BigDecimal d, int places) {
        return d.setScale(places, RoundingMode.HALF_UP);
    }

    /** a / b con {@link #DIVISION_PRECISION} decimales, con el medio alejándose de cero. */
    public static BigDecimal divide(BigDecimal a, BigDecimal b) {
        return a.divide(b, DIVISION_PRECISION, RoundingMode.HALF_UP);
    }

    /** Dice si los dos son numéricamente iguales (10.0 y 10.00 lo son). */
    public static boolean equal(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) == 0;
    }

    /**
     * La parte entera, truncando hacia cero. Si no cabe en un {@code long}, se queda con sus 64
     * bits bajos.
     */
    public static long intPart(BigDecimal d) {
        return d.longValue();
    }
}
