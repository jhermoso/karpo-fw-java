package io.github.jhermoso.karpo.fw.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.testing.Golden;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoJsonTest {

    private static final List<List<String>> ROWS = Golden.rows(GoJsonTest.class, "json-valid-go.tsv");

    @Test
    void sameVerdictAsGoForEveryRow() {
        assertTrue(ROWS.size() >= 150, "the table has at least 150 rows");
        for (List<String> row : ROWS) {
            if (row.get(0).equals("repeat")) {
                int times = Integer.parseInt(row.get(2));
                String input = row.get(1).repeat(times) + row.get(3) + row.get(4).repeat(times);
                assertEquals(Boolean.parseBoolean(row.get(5)), GoJson.isValid(input), () -> "repeat " + row);
            } else {
                assertEquals(Boolean.parseBoolean(row.get(1)), GoJson.isValid(row.get(0)), () -> "input " + row.get(0));
            }
        }
    }

    @Test
    void nullIsRejected() {
        assertThrows(NullPointerException.class, () -> GoJson.isValid(null));
    }
}
