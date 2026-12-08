package io.github.jhermoso.karpo.fw.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.testing.Golden;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoFloatTest {

    private static final List<List<String>> ROWS = Golden.rows(GoFloatTest.class, "float-g-go.tsv");

    @Test
    void sameTextAsGoForEveryRow() {
        assertTrue(ROWS.size() >= 200, "the table has at least 200 rows");
        for (List<String> row : ROWS) {
            double v = Double.longBitsToDouble(Long.parseUnsignedLong(row.get(0), 16));
            assertEquals(row.get(1), GoFloat.format(v), () -> "'g' of bits " + row.get(0));
            if (row.get(2).equals("error")) {
                IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> GoFloat.json(v));
                assertEquals("unsupported value: " + row.get(1), e.getMessage());
            } else {
                assertEquals(row.get(2), GoFloat.json(v), () -> "json of bits " + row.get(0));
            }
        }
    }

    /**
     * Los únicos valores en que el atajo de una cifra puede cambiar algo son ±k·MIN_VALUE con
     * k ≤ 20 (correspondencias, §4.6): se comparan todos con el decimal más corto que vuelve a dar
     * el valor, el más cercano si hay varios, que es lo que elige Go.
     */
    @Test
    void smallestSubnormalsGiveTheShortestRoundTripDigits() {
        for (int k = 1; k <= 20; k++) {
            for (double x : new double[] {k * Double.MIN_VALUE, -k * Double.MIN_VALUE}) {
                BigDecimal expected = shortest(x);
                BigDecimal actual = new BigDecimal(GoFloat.json(x));
                assertEquals(0, expected.compareTo(actual), k + ": " + GoFloat.json(x));
                assertEquals(expected.stripTrailingZeros().precision(), actual.stripTrailingZeros().precision(),
                        k + ": " + GoFloat.json(x));
            }
        }
    }

    private static BigDecimal shortest(double x) {
        BigDecimal exact = new BigDecimal(x);
        for (int n = 1; n <= 17; n++) {
            BigDecimal r = exact.round(new MathContext(n, RoundingMode.HALF_EVEN));
            if (r.doubleValue() == x) {
                return r;
            }
        }
        throw new AssertionError("no round trip for " + x);
    }
}
