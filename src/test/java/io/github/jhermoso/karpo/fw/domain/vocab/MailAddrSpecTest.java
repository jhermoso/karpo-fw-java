package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** El analizador traducido, contra net/mail.ParseAddress de Go, sin las reglas de {@link Email}. */
class MailAddrSpecTest {

    private static final List<List<String>> ROWS = GoTable.rows("mail-raw-go.tsv");

    @Test
    void everyRowOfTheGoTableAgreesWithGo() {
        assertTrue(ROWS.size() >= 100, "the table has " + ROWS.size() + " rows");
        int found = 0;
        for (List<String> row : ROWS) {
            String input = row.get(1);
            String go = row.get(2);
            Optional<String> java = MailAddrSpec.parseAddress(input);
            if (java.isPresent()) {
                // Lo que aquí se reconoce es lo que Go devuelve, sin nombre.
                assertEquals(go, "ok \n" + java.get(), () -> "mail " + input);
                found++;
            } else if (!go.equals("err")) {
                // Lo que aquí no se analiza (comillas, «nombre <dirección>», comentarios) nunca
                // devuelve en Go la misma cadena sin nombre, que es lo único que Email acepta.
                assertNotEquals("ok \n" + input, go, () -> "mail " + input);
            }
        }
        assertTrue(found >= 25, found + " addresses found");
    }

    @Test
    void spacesAroundAreSkippedAsGoSkipsThem() {
        assertEquals(Optional.of("a@x.com"), MailAddrSpec.parseAddress(" \ta@x.com"));
        assertEquals(Optional.of("a@x.com"), MailAddrSpec.parseAddress("a@x.com \t"));
        assertEquals(Optional.of("a@x.com"), MailAddrSpec.parseAddress("a@ \tx.com"));
        assertEquals(Optional.of("a@[1.2.3.4]"), MailAddrSpec.parseAddress("a@ [1.2.3.4] "));
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("a @x.com"));
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("a[1.2.3.4]"), "the @ is not optional");
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress(" "));
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("a@ "));
    }

    @Test
    void theThreePathsLeftOut() {
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("\"a\"@x.com"));
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("A <a@x.com>"));
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("a@x.com (c)"));
    }
}
