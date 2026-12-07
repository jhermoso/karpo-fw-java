package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DecimalsTest {

    private static BigDecimal d(String s) {
        return Decimals.parse(s);
    }

    @Test
    void stringMinPlaces() {
        Map<String, String> cases = Map.of("7.3750", "7.375", "5", "5.00", "19.9990", "19.999", "0", "0.00",
            "-0.125", "-0.125", "12.5", "12.50");
        cases.forEach((in, want) -> assertEquals(want, Decimals.stringMinPlaces(d(in), 2), in));
    }

    @Test
    void stringMinPlacesEdges() {
        assertEquals("1000.00", Decimals.stringMinPlaces(d("1000"), 2), "trailing integer zeros are not decimals");
        assertEquals("1000", Decimals.stringMinPlaces(d("1000"), 0));
        assertEquals("7.375", Decimals.stringMinPlaces(d("7.375"), 3));
        assertEquals("7.3750", Decimals.stringMinPlaces(d("7.375"), 4));
        assertEquals("0.5", Decimals.stringMinPlaces(d(".50"), 0));
    }

    // Un decimal se escribe sin exponente: con él, una comparación podría construir un entero de
    // millones de cifras.
    @Test
    void parseWithoutExponent() {
        for (String ok : List.of("5", " 5000.00 ", "-1.5", "+5", ".5", "5.")) {
            d(ok);
        }
        for (String bad : List.of("", "1e3", "1E-3", "5e50000000", "1,5", "abc", "--1", ".")) {
            assertThrows(io.github.jhermoso.karpo.fw.domain.ValidationException.class, () -> d(bad), bad);
        }
    }

    @Test
    void parseValuesAndError() {
        assertEquals(0, d("5.").compareTo(BigDecimal.valueOf(5)));
        assertEquals(0, d(".5").compareTo(new BigDecimal("0.5")));
        assertEquals(0, d("+5").compareTo(BigDecimal.valueOf(5)));
        assertEquals(0, d(" 5000.00 ").compareTo(BigDecimal.valueOf(5000)));
        assertEquals(new BigDecimal("-1.5"), d("-1.5"));
        // El mensaje cita la entrada ya recortada; el campo va vacío.
        assertInvalid("", "decimal", "invalid decimal number \"1e3\"", () -> d(" 1e3 "));
        assertInvalid("", "decimal", "invalid decimal number \"\"", () -> d("   "));
        // Sólo dígitos ASCII, sin signo dentro ni espacios dentro.
        for (String bad : List.of("٣", "1 2", "1.2.3", "+", "-", "+.", "0x10", "1_000", "5-", "NaN", "Infinity")) {
            assertInvalid("", "decimal", "invalid decimal number \"" + bad + "\"", () -> d(bad));
        }
        assertThrows(NullPointerException.class, () -> Decimals.parse(null));
    }

    @Test
    void toPlain() {
        assertEquals("12.5", Decimals.toPlain(d("12.50")));
        assertEquals("1000", Decimals.toPlain(d("1000")), "never 1E+3");
        assertEquals("0", Decimals.toPlain(d("-0.0")));
        assertEquals("1000", Decimals.toPlain(new BigDecimal("1E+3")));
        assertEquals("-0.001", Decimals.toPlain(d("-0.0010")));
    }

    @Test
    void roundHalfAwayFromZero() {
        assertEquals("2.68", Decimals.round(d("2.675"), 2).toPlainString());
        assertEquals("-2.68", Decimals.round(d("-2.675"), 2).toPlainString());
        assertEquals("2.67", Decimals.round(d("2.665"), 2).toPlainString());
        assertEquals("0.01", Decimals.round(d("0.005"), 2).toPlainString());
        assertEquals("-0.01", Decimals.round(d("-0.005"), 2).toPlainString());
        assertEquals("3", Decimals.round(d("2.5"), 0).toPlainString());
        assertEquals("-3", Decimals.round(d("-2.5"), 0).toPlainString());
        assertEquals("2.67", Decimals.round(d("2.674"), 2).toPlainString());
    }

    @Test
    void toFixed() {
        assertEquals("0.00", Decimals.toFixed(d("-0.001"), 2), "no negative zero");
        assertEquals("12.50", Decimals.toFixed(d("12.5"), 2));
        assertEquals("1000.00", Decimals.toFixed(new BigDecimal("1E+3"), 2));
        assertEquals("2.68", Decimals.toFixed(d("2.675"), 2));
        assertEquals("1235", Decimals.toFixed(d("1234.5"), 0));
    }

    @Test
    void divide() {
        assertEquals(16, Decimals.DIVISION_PRECISION);
        assertEquals("0.3333333333333333", Decimals.toPlain(Decimals.divide(d("1"), d("3"))));
        assertEquals("0.6666666666666667", Decimals.toPlain(Decimals.divide(d("2"), d("3"))));
        assertEquals("-0.6666666666666667", Decimals.toPlain(Decimals.divide(d("-2"), d("3"))));
        assertEquals("0.21", Decimals.toPlain(Decimals.divide(d("21"), d("100"))));
        assertEquals("0.1666666666666667", Decimals.toPlain(Decimals.divide(d("1"), d("6"))));
        assertThrows(ArithmeticException.class, () -> Decimals.divide(d("1"), d("0")));
    }

    @Test
    void equalIgnoresScale() {
        assertTrue(Decimals.equal(d("10.0"), d("10.00")));
        assertTrue(Decimals.equal(d("0"), d("-0.00")));
        assertFalse(Decimals.equal(d("10.0"), d("10.01")));
    }

    @Test
    void intPartTruncatesAndWrapsLikeInt64() {
        assertEquals(-2537764290115403777L, Decimals.intPart(d("99999999999999999999999999")));
        assertEquals(-1, Decimals.intPart(d("-1.9")));
        assertEquals(1, Decimals.intPart(d("1.9")));
        assertEquals(0, Decimals.intPart(d("0.99")));
    }
}
