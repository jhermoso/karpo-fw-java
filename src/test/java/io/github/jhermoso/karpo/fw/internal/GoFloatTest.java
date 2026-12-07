package io.github.jhermoso.karpo.fw.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.testing.Golden;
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
}
