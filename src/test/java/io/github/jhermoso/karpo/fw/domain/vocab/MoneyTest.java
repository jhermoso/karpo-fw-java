package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class MoneyTest {

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }

    private static void assertMismatch(String message, Executable action) {
        RuleViolationException e = assertThrows(RuleViolationException.class, action);
        assertEquals(Optional.of(Money.CURRENCY_MISMATCH), e.code());
        assertEquals(Optional.of(message), e.message());
    }

    private static List<String> texts(List<Money> shares) {
        return shares.stream().map(Money::toString).toList();
    }

    @Test
    void money() {
        Money a = eur("10.10");
        Money b = eur("0.20");
        assertEquals("10.30 EUR", a.add(b).toString());
        assertThrows(RuleViolationException.class, () -> a.add(Money.of("1", "USD")),
            "mixing currencies must be a rule violation");
        assertEquals("2.68 EUR", eur("2.675").round().toString(), "round half away from zero");
        assertEquals("1235 JPY", Money.of("1234.5", "JPY").round().toString(), "JPY has no minor units");

        List<Money> shares = eur("100.00").allocate(1, 1, 1);
        Money total = Money.zero(CurrencyCode.EUR);
        for (Money s : shares) {
            total = total.add(s);
        }
        assertEquals("33.34 EUR", shares.get(0).toString());
        assertEquals("33.33 EUR", shares.get(2).toString());
        assertEquals(eur("100"), total, "allocation must not lose cents");

        List<Money> neg = eur("-0.05").allocate(1, 1);
        assertEquals(List.of("-0.03 EUR", "-0.02 EUR"), texts(neg));
        // La ida y vuelta JSON de Go queda pendiente de la capa de serialización.
    }

    @Test
    void construction() {
        Money m = Money.of(new BigDecimal("12.50"), CurrencyCode.EUR);
        assertEquals(new BigDecimal("12.50"), m.amount());
        assertEquals(CurrencyCode.EUR, m.currency());
        assertEquals(m, Money.of(" 12.5 ", " eur "));
        assertEquals("0.00 EUR", Money.zero(CurrencyCode.EUR).toString());
        assertEquals("money.currency_mismatch", Money.CURRENCY_MISMATCH);

        assertInvalid("currency", "required", "currency is required", () -> Money.of(BigDecimal.ONE, null));
        assertInvalid("currency", "required", "currency is required", () -> new Money(null, null));
        assertThrows(NullPointerException.class, () -> Money.of(null, CurrencyCode.EUR));
        assertInvalid("", "decimal", "invalid decimal number \"1e3\"", () -> Money.of("1e3", "EUR"));
        assertInvalid("currency", "iso4217", "unknown ISO 4217 currency \"ABC\"", () -> Money.of("1", "ABC"));
    }

    @Test
    void signs() {
        assertTrue(eur("0").isZeroAmount());
        assertTrue(eur("0.00").isZeroAmount());
        assertFalse(eur("0.01").isZeroAmount());
        assertFalse(eur("-0.01").isZeroAmount());
        assertTrue(eur("-0.01").isNegative());
        assertFalse(eur("0").isNegative());
        assertFalse(eur("0.01").isNegative());
    }

    @Test
    void arithmetic() {
        Money usd = Money.of("1", "USD");
        assertEquals("9.90 EUR", eur("10.10").subtract(eur("0.20")).toString());
        assertEquals("-0.10 EUR", eur("0.10").subtract(eur("0.20")).toString());
        assertEquals("-10.10 EUR", eur("10.10").negate().toString());
        assertEquals(eur("10.10"), eur("-10.10").negate());
        // multiply no redondea.
        assertEquals(new BigDecimal("3.333"), eur("1.111").multiply(BigDecimal.valueOf(3)).amount());
        assertEquals(CurrencyCode.EUR, eur("1").multiply(BigDecimal.TEN).currency());
        // round no cambia la moneda y deja la escala de la moneda.
        assertEquals(new BigDecimal("2.68"), eur("2.675").round().amount());
        assertEquals("1.235 KWD", Money.of("1.2345", "KWD").round().toString());
        assertEquals("-2.68 EUR", eur("-2.675").round().toString());

        assertMismatch("cannot combine EUR and USD", () -> eur("1").add(usd));
        assertMismatch("cannot combine USD and EUR", () -> usd.subtract(eur("1")));
        assertMismatch("cannot combine EUR and USD", () -> eur("1").compare(usd));
    }

    @Test
    void compare() {
        assertEquals(-1, eur("1").compare(eur("2")));
        assertEquals(0, eur("2.0").compare(eur("2.00")));
        assertEquals(1, eur("2").compare(eur("1")));
    }

    @Test
    void equalityIsNumeric() {
        assertEquals(eur("10.0"), eur("10.00"));
        assertEquals(eur("10.0").hashCode(), eur("10.00").hashCode());
        assertEquals(eur("0"), eur("0.00"));
        assertEquals(eur("0").hashCode(), eur("0.00").hashCode());
        assertEquals(31 * CurrencyCode.EUR.hashCode() + new BigDecimal("12.5").hashCode(), eur("12.50").hashCode());
        assertNotEquals(eur("10"), eur("10.01"));
        assertNotEquals(eur("10"), Money.of("10", "USD"));
        assertNotEquals(eur("10"), new BigDecimal("10"));
        assertFalse(eur("10").equals(null));
    }

    @Test
    void text() {
        assertEquals("12.50 EUR", eur("12.5").toString());
        assertEquals("12.35 EUR", eur("12.345").toString(), "toString rounds half away from zero");
        assertEquals("0.00 EUR", eur("-0.001").toString());
        assertEquals("1235 JPY", Money.of("1234.5", "JPY").toString());
        assertEquals("1.500 KWD", Money.of("1.5", "KWD").toString());
    }

    @Test
    void allocateKeepsTheRoundedTotal() {
        assertEquals(List.of("0.00 EUR", "0.03 EUR", "0.00 EUR", "0.02 EUR"), texts(eur("0.05").allocate(0, 1, 0, 1)),
            "the remainder starts at the first share with a non-zero ratio");
        assertEquals(List.of("10.00 EUR"), texts(eur("10").allocate(7)));
        assertEquals(List.of("34 JPY", "33 JPY", "33 JPY"), texts(Money.of("100", "JPY").allocate(1, 1, 1)));
        assertEquals(List.of("0.334 KWD", "0.333 KWD", "0.333 KWD"), texts(Money.of("1", "KWD").allocate(1, 1, 1)));
        assertEquals(List.of("0.02 EUR", "0.02 EUR", "0.01 EUR"), texts(eur("0.05").allocate(1, 1, 1)));
        assertEquals(List.of("-0.02 EUR", "-0.02 EUR", "-0.01 EUR"), texts(eur("-0.05").allocate(1, 1, 1)));
        assertEquals(List.of("25.00 EUR", "75.00 EUR"), texts(eur("100").allocate(1, 3)));
        // Se reparte el importe ya redondeado.
        assertEquals(List.of("0.07 EUR", "0.06 EUR"), texts(eur("0.125").allocate(1, 1)));
        assertEquals(List.of("0.00 EUR", "0.00 EUR"), texts(eur("0").allocate(1, 1)));

        for (Money m : List.of(eur("-100.01"), eur("0.07"), Money.of("1001", "JPY"), Money.of("-10.0005", "KWD"))) {
            Money sum = Money.zero(m.currency());
            for (Money share : m.allocate(3, 0, 2, 1)) {
                sum = sum.add(share);
            }
            assertEquals(m.round(), sum, m.toString());
        }
        assertThrows(UnsupportedOperationException.class, () -> eur("1").allocate(1).add(eur("1")));
    }

    @Test
    void allocateRejectsBadRatios() {
        assertInvalid("ratios", "range", "ratios must not be negative", () -> eur("1").allocate(1, -1));
        assertInvalid("ratios", "range", "ratios must not be negative", () -> eur("1").allocate(-1, 1));
        assertInvalid("ratios", "required", "at least one positive ratio is required", () -> eur("1").allocate());
        assertInvalid("ratios", "required", "at least one positive ratio is required", () -> eur("1").allocate(0, 0));
        assertEquals(List.of("0.00 EUR", "1.00 EUR"), texts(eur("1").allocate(0, 1)));
    }
}
