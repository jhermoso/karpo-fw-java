package io.github.jhermoso.karpo.fw.internal;

import java.math.BigDecimal;

/**
 * Los dos formatos de coma flotante de Go que el framework reproduce: {@code
 * strconv.FormatFloat(v, 'g', -1, 64)} y el de {@code encoding/json}. Escrito desde la
 * documentación de ambos; lo fija la tabla {@code float-g-go.tsv}.
 */
public final class GoFloat {

    private GoFloat() {
    }

    /**
     * El formato {@code 'g'} con la precisión mínima: los dígitos más cortos que distinguen el
     * valor, en notación exponencial ({@code 1e+06}, con al menos dos cifras de exponente) si el
     * exponente decimal es menor que -4 o mayor o igual que 6. Los no finitos son {@code NaN},
     * {@code +Inf} y {@code -Inf}.
     */
    public static String format(double v) {
        if (Double.isNaN(v)) {
            return "NaN";
        }
        if (Double.isInfinite(v)) {
            return v > 0 ? "+Inf" : "-Inf";
        }
        Digits d = Digits.of(v);
        if (d.exponent < -4 || d.exponent >= 6) {
            return d.exponential(true);
        }
        return d.plain();
    }

    /**
     * El formato de {@code encoding/json}: decimal, salvo que el valor absoluto sea menor que 1e-6
     * o mayor o igual que 1e21, que va en exponencial con el exponente sin cero de relleno.
     *
     * @throws IllegalArgumentException si el valor no es finito (JSON no lo puede escribir)
     */
    public static String json(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new IllegalArgumentException("unsupported value: " + format(v));
        }
        Digits d = Digits.of(v);
        double abs = Math.abs(v);
        if (abs != 0 && (abs < 1e-6 || abs >= 1e21)) {
            return d.exponential(false);
        }
        return d.plain();
    }

    /** El valor como signo, dígitos significativos (sin ceros finales) y exponente decimal del primero. */
    private record Digits(boolean negative, String digits, int exponent) {

        static Digits of(double v) {
            boolean negative = v < 0 || 1 / v < 0; // cuenta el cero negativo
            double abs = Math.abs(v);
            if (abs == 0) {
                return new Digits(negative, "0", 0);
            }
            BigDecimal shortest = new BigDecimal(Double.toString(abs)).stripTrailingZeros();
            String digits = shortest.unscaledValue().toString();
            int exponent = digits.length() - 1 - shortest.scale();
            if (digits.length() == 2) {
                // Double.toString nunca da menos de dos dígitos; Go sí, si uno basta para distinguir
                // el valor. Basta con probar el redondeo de los dos: Double.toString (JDK 19+) elige
                // el de dos cifras más cercano, así que otro de una cifra que también leyese como el
                // valor exigiría un semi-ulp de al menos 0,25 unidades de la última cifra, y eso
                // sólo pasa con ±MIN_VALUE y ±2·MIN_VALUE, y en los dos casos el redondeo ya acierta
                // (correspondencias, §4.6): para 2·MIN_VALUE, «9.9E-324» redondea a 10, que da 1e-323.
                int candidate = (digits.charAt(0) - '0') + (digits.charAt(1) >= '5' ? 1 : 0);
                if (Double.parseDouble(candidate + "e" + exponent) == abs) {
                    return candidate == 10 ? new Digits(negative, "1", exponent + 1)
                            : new Digits(negative, Integer.toString(candidate), exponent);
                }
            }
            return new Digits(negative, digits, exponent);
        }

        /** {@code d.ddde±xx}; con {@code pad}, el exponente lleva al menos dos cifras. */
        String exponential(boolean pad) {
            StringBuilder b = new StringBuilder();
            if (negative) {
                b.append('-');
            }
            b.append(digits.charAt(0));
            if (digits.length() > 1) {
                b.append('.').append(digits, 1, digits.length());
            }
            b.append('e').append(exponent < 0 ? '-' : '+');
            int abs = Math.abs(exponent);
            if (pad && abs < 10) {
                b.append('0');
            }
            return b.append(abs).toString();
        }

        /** Sin exponente y sin ceros sobrantes. */
        String plain() {
            StringBuilder b = new StringBuilder();
            if (negative) {
                b.append('-');
            }
            if (exponent < 0) {
                b.append("0.").append("0".repeat(-exponent - 1)).append(digits);
            } else if (digits.length() <= exponent + 1) {
                b.append(digits).append("0".repeat(exponent + 1 - digits.length()));
            } else {
                b.append(digits, 0, exponent + 1).append('.').append(digits, exponent + 1, digits.length());
            }
            return b.toString();
        }
    }
}
