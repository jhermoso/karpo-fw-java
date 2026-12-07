package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PercentageTest {

    // Los descuentos encadenados no se suman: 5 y 10 dan 14.5 (0,95 × 0,90); 12.5 y 7.25, 18.84375,
    // exacto; sin ninguno, 0.
    @Test
    void chainedDiscount() {
        Map<String, List<String>> cases = Map.of("14.5", List.of("5", "10"), "18.84375", List.of("12.5", "7.25"),
            "0", List.of(), "100", List.of("100", "3"));
        cases.forEach((want, ds) -> {
            BigDecimal[] in = ds.stream().map(Decimals::parse).toArray(BigDecimal[]::new);
            BigDecimal got = Percentage.chainedDiscount(in);
            assertTrue(Decimals.equal(got, Decimals.parse(want)), ds + ": " + got + ", want " + want);
        });
    }

    @Test
    void chainedDiscountDividesWithSixteenDecimals() {
        // Resultado de Go (shopspring/decimal v1.4.0) para 33.333333333333333333 y 10.
        BigDecimal got = Percentage.chainedDiscount(new BigDecimal("33.333333333333333333"), BigDecimal.TEN);
        assertEquals("40", Decimals.toPlain(got));
    }

    @Test
    void percentage() {
        Percentage vat = Percentage.of("21");
        assertEquals("21.00 EUR", vat.applyTo(Money.of("100", "EUR")).round().toString());
        assertEquals("121.00 EUR", vat.addTo(Money.of("100", "EUR")).round().toString());
        // No se limita a 0-100.
        assertTrue(Percentage.of("150").within(BigDecimal.ZERO, BigDecimal.valueOf(200)));
        assertFalse(Percentage.of("150").within(BigDecimal.ZERO, BigDecimal.valueOf(100)), "range checks are explicit");
        assertEquals(vat, Percentage.ofFraction(Decimals.parse("0.21")));
    }

    @Test
    void pointsFractionAndText() {
        Percentage p = Percentage.of(new BigDecimal("21.50"));
        assertEquals(new BigDecimal("21.50"), p.points());
        assertEquals("21.5%", p.toString());
        assertEquals("21%", Percentage.of("21").toString());
        assertEquals("-3%", Percentage.of("-3.0").toString());
        assertEquals("100%", Percentage.of(new BigDecimal("1E+2")).toString());
        assertEquals("0.215", Decimals.toPlain(p.fraction()));
        assertEquals("0.3333333333333333", Decimals.toPlain(Percentage.of("33.33333333333333333").fraction()));
        assertEquals("21", Decimals.toPlain(Percentage.ofFraction(new BigDecimal("0.21")).points()));
        assertInvalid("", "decimal", "invalid decimal number \"21%\"", () -> Percentage.of("21%"));
        assertThrows(NullPointerException.class, () -> Percentage.of((BigDecimal) null));
    }

    @Test
    void withinIsClosed() {
        Percentage p = Percentage.of("21");
        BigDecimal lo = new BigDecimal("21.0");
        assertTrue(p.within(lo, lo));
        assertTrue(p.within(BigDecimal.ZERO, lo));
        assertTrue(p.within(lo, BigDecimal.valueOf(100)));
        assertFalse(p.within(new BigDecimal("21.01"), BigDecimal.valueOf(100)));
        assertFalse(p.within(BigDecimal.ZERO, new BigDecimal("20.99")));
    }

    @Test
    void applyToKeepsFullPrecision() {
        Money m = Percentage.of("7.5").applyTo(Money.of("33.33", "EUR"));
        assertEquals("2.49975", Decimals.toPlain(m.amount()));
        assertEquals("35.82975", Decimals.toPlain(Percentage.of("7.5").addTo(Money.of("33.33", "EUR")).amount()));
        assertEquals("-10.00 EUR", Percentage.of("-10").applyTo(Money.of("100", "EUR")).toString());
        assertEquals("90.00 EUR", Percentage.of("-10").addTo(Money.of("100", "EUR")).toString());
    }

    @Test
    void equalityIsNumeric() {
        assertEquals(Percentage.of("21"), Percentage.of("21.00"));
        assertEquals(Percentage.of("21").hashCode(), Percentage.of("21.00").hashCode());
        assertEquals(new BigDecimal("21.5").hashCode(), Percentage.of("21.50").hashCode());
        assertNotEquals(Percentage.of("21"), Percentage.of("21.01"));
        assertNotEquals(Percentage.of("21"), new BigDecimal("21"));
        assertFalse(Percentage.of("21").equals(null));
    }
}
