package io.github.jhermoso.karpo.fw.domain.vocab;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Un porcentaje expresado en puntos: 21 significa 21 %. No se limita a 0–100 (recargos,
 * variaciones y ajustes negativos son porcentajes válidos) y la aritmética nunca recorta en
 * silencio; {@link #within} sirve para imponer un rango de negocio.
 *
 * <p>Dos porcentajes son iguales si lo son numéricamente: 21 y 21.0 lo son.
 */
public record Percentage(BigDecimal points) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public Percentage {
        Objects.requireNonNull(points, "points");
    }

    /** Un porcentaje a partir de puntos (21 → 21 %). */
    public static Percentage of(BigDecimal points) {
        return new Percentage(points);
    }

    /** Analiza los puntos ("21.5"). */
    public static Percentage of(String points) {
        return new Percentage(Decimals.parse(points));
    }

    /** Un porcentaje a partir de una fracción (0.21 → 21 %). */
    public static Percentage ofFraction(BigDecimal fraction) {
        return new Percentage(fraction.multiply(HUNDRED));
    }

    /** El valor como fracción (0.21 para 21 %). */
    public BigDecimal fraction() {
        return Decimals.divide(points, HUNDRED);
    }

    /** Dice si lo <= this <= hi (en puntos). */
    public boolean within(BigDecimal lo, BigDecimal hi) {
        return points.compareTo(lo) >= 0 && points.compareTo(hi) <= 0;
    }

    /** El porcentaje de un importe (con toda la precisión; se redondea con {@link Money#round}). */
    public Money applyTo(Money m) {
        return m.multiply(fraction());
    }

    /** El importe aumentado en el porcentaje (neto → bruto). */
    public Money addTo(Money m) {
        return m.multiply(BigDecimal.ONE.add(fraction()));
    }

    /**
     * El descuento único, en puntos, que equivale a aplicar varios descuentos uno detrás de otro:
     * 5 y 10 dan 14.5, porque 0,95 × 0,90 = 0,855, y no 15.
     */
    public static BigDecimal chainedDiscount(BigDecimal... discounts) {
        BigDecimal left = HUNDRED;
        for (BigDecimal d : discounts) {
            left = Decimals.divide(left.multiply(HUNDRED.subtract(d)), HUNDRED);
        }
        return HUNDRED.subtract(left);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Percentage other && Decimals.equal(points, other.points);
    }

    @Override
    public int hashCode() {
        return points.stripTrailingZeros().hashCode();
    }

    /** Devuelve "21%". */
    @Override
    public String toString() {
        return Decimals.toPlain(points) + "%";
    }
}
