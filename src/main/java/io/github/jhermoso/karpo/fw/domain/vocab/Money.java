package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Un importe en una moneda. La aritmética entre monedas distintas falla con una violación de regla
 * en lugar de convertir en silencio. El importe conserva toda la precisión (precios unitarios,
 * tipos); {@link #round} lo ajusta a las unidades menores de la moneda.
 *
 * <p>Dos importes son iguales si tienen la misma moneda y son numéricamente iguales: 10.0 EUR y
 * 10.00 EUR lo son.
 */
public record Money(BigDecimal amount, CurrencyCode currency) {

    /** El código de la violación de regla que se lanza al mezclar monedas. */
    public static final String CURRENCY_MISMATCH = "money.currency_mismatch";

    public Money {
        if (currency == null) {
            throw Vocab.invalid("currency", "required", "currency is required");
        }
        Objects.requireNonNull(amount, "amount");
    }

    /** Un importe en una moneda. */
    public static Money of(BigDecimal amount, CurrencyCode currency) {
        return new Money(amount, currency);
    }

    /** Analiza el importe (p. ej. "12.50") y la moneda. */
    public static Money of(String amount, String currency) {
        return new Money(Decimals.parse(amount), CurrencyCode.of(currency));
    }

    /** Cero en esa moneda. */
    public static Money zero(CurrencyCode currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    /** Dice si el importe es cero. */
    public boolean isZeroAmount() {
        return amount.signum() == 0;
    }

    /** Dice si el importe es menor que cero. */
    public boolean isNegative() {
        return amount.signum() < 0;
    }

    private void same(Money other) {
        if (!currency.equals(other.currency)) {
            throw new RuleViolationException(CURRENCY_MISMATCH, "cannot combine " + currency + " and " + other.currency);
        }
    }

    /** this + other (misma moneda). */
    public Money add(Money other) {
        same(other);
        return new Money(amount.add(other.amount), currency);
    }

    /** this - other (misma moneda). */
    public Money subtract(Money other) {
        same(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    /** this * factor (cantidades, tipos). El resultado conserva toda la precisión. */
    public Money multiply(BigDecimal factor) {
        return new Money(amount.multiply(factor), currency);
    }

    /** -this. */
    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    /** Redondea el importe a las unidades menores de la moneda, con el medio alejándose de cero. */
    public Money round() {
        return new Money(Decimals.round(amount, currency.minorUnits()), currency);
    }

    /** Compara dos importes de la misma moneda (-1, 0, 1). */
    public int compare(Money other) {
        same(other);
        return amount.compareTo(other.amount);
    }

    /**
     * Reparte el importe redondeado según ratios sin perder ni crear unidades menores: el resto se
     * distribuye de una unidad menor en una, empezando por las primeras partes (plazos, reparto de
     * costes...). Los ratios no pueden ser negativos ni todos cero.
     */
    public List<Money> allocate(long... ratios) {
        long total = 0;
        for (long r : ratios) {
            if (r < 0) {
                throw Vocab.invalid("ratios", "range", "ratios must not be negative");
            }
            total += r;
        }
        if (total == 0) {
            throw Vocab.invalid("ratios", "required", "at least one positive ratio is required");
        }
        int minor = currency.minorUnits();
        long units = Decimals.intPart(round().amount.movePointRight(minor)); // importe en unidades menores
        long[] shares = new long[ratios.length];
        long allocated = 0;
        for (int i = 0; i < ratios.length; i++) {
            shares[i] = units * ratios[i] / total;
            allocated += shares[i];
        }
        long step = Long.signum(units); // con cero unidades no queda resto que repartir
        for (int i = 0; allocated != units; i = (i + 1) % shares.length) {
            if (ratios[i] == 0) {
                continue;
            }
            shares[i] += step;
            allocated += step;
        }
        List<Money> out = new ArrayList<>(shares.length);
        for (long share : shares) {
            out.add(new Money(BigDecimal.valueOf(share, minor), currency));
        }
        return List.copyOf(out);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Money other && currency.equals(other.currency) && Decimals.equal(amount, other.amount);
    }

    @Override
    public int hashCode() {
        return 31 * currency.hashCode() + amount.stripTrailingZeros().hashCode();
    }

    /** Devuelve "12.50 EUR". */
    @Override
    public String toString() {
        return Decimals.toFixed(amount, currency.minorUnits()) + " " + currency;
    }
}
