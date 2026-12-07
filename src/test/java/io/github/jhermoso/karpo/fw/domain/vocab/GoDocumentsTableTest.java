package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Recorre la tabla de resultados de karpo-fw-go para dígitos de control, documentos, IBAN y
 * teléfonos: cada fila debe dar aquí lo mismo que dio en Go.
 */
class GoDocumentsTableTest {

    private static final List<List<String>> ROWS = GoTable.rows("documents-go.tsv");

    private static String run(List<String> row) {
        return switch (row.get(0)) {
            case "check" -> switch (CheckDigits.check(row.get(1), row.get(2))) {
                case VALID -> "valid";
                case INVALID -> "invalid";
                case UNKNOWN_KEY -> "unknown";
            };
            case "normalize" -> CheckDigits.normalizeDocumentNumber(row.get(1));
            case "ident" -> GoTable.outcome(() -> {
                Identification id = Identification.of(new DocumentKind(row.get(1)), CountryCode.of(row.get(2)),
                    row.get(3));
                return id.number() + " " + id;
            });
            case "iban" -> GoTable.outcome(() -> {
                IBAN iban = IBAN.of(row.get(1));
                return iban + " " + iban.country() + " " + iban.formatted();
            });
            case "phone" -> GoTable.outcome(() -> describe(Phone.of(row.get(1))));
            case "phonedef" -> GoTable.outcome(() -> describe(Phone.of(row.get(1), row.get(2))));
            default -> throw new IllegalStateException("unknown operation " + row.get(0));
        };
    }

    private static String describe(Phone p) {
        return p.callingCode() + " " + p.nationalNumber() + " " + p + " " + p.formatted();
    }

    @Test
    void everyRowGivesWhatGoGave() {
        assertTrue(ROWS.size() > 5000, "the table has " + ROWS.size() + " rows");
        int checked = 0;
        for (List<String> row : ROWS) {
            assertEquals(row.getLast(), run(row), () -> String.join(" | ", row));
            checked++;
        }
        assertEquals(ROWS.size(), checked);
    }

    @Test
    void theTableCoversEveryOperation() {
        for (String op : List.of("check", "normalize", "ident", "iban", "phone", "phonedef")) {
            assertTrue(ROWS.stream().anyMatch(r -> r.get(0).equals(op)), op);
        }
    }
}
