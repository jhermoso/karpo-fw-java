package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EmailTest {

    private static final List<List<String>> ROWS = GoTable.rows("email-go.tsv");

    @Test
    void email() {
        Email e = Email.of(" John.Doe@Example.COM ");
        // localPart y domain se derivan del valor normalizado.
        assertEquals("john.doe@example.com", e.toString());
        assertEquals("john.doe", e.localPart());
        assertEquals("example.com", e.domain());
        for (String bad : List.of("", "no-at", "a@b", "John <j@x.com>", "a@-x.com", "a@x..com")) {
            assertValidation(() -> Email.of(bad));
        }
    }

    @Test
    void everyRowOfTheGoTableGivesWhatGoGave() {
        assertTrue(ROWS.size() >= 80, "the table has " + ROWS.size() + " rows");
        for (List<String> row : ROWS) {
            String got = GoTable.outcome(() -> {
                Email e = Email.of(row.get(1));
                return e.value() + "\n" + e.localPart() + "\n" + e.domain();
            });
            assertEquals(row.get(2), got, () -> "email " + row.get(1));
        }
    }

    @Test
    void everyErrorCode() {
        assertEquals(254, Email.MAX_LENGTH);
        assertInvalid("email", "required", "e-mail is required", () -> Email.of(""));
        assertInvalid("email", "required", "e-mail is required", () -> Email.of("  \t"));
        String local = "a".repeat(64);
        String tooLong = local + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(62);
        assertEquals(255, tooLong.length());
        assertInvalid("email", "length", "e-mail must have at most 254 characters", () -> Email.of(tooLong));
        assertEquals(254, Email.of(tooLong.substring(0, 254)).value().length());
        // El mensaje cita la entrada ya recortada.
        assertInvalid("email", "format", "invalid e-mail \"no-at\"", () -> Email.of("  no-at "));
        assertInvalid("email", "format", "invalid e-mail \"a@b\"", () -> Email.of("a@b"));
        assertInvalid("email", "format", "invalid e-mail \"" + "a".repeat(65) + "@x.com\"",
            () -> Email.of("a".repeat(65) + "@x.com"));
        assertThrows(NullPointerException.class, () -> Email.of(null));
    }

    @Test
    void theLimitsCountWhatGoCounts() {
        // La dirección, en caracteres: 254 «ñ» y compañía caben aunque sean más bytes.
        String wide = "ñ".repeat(32) + "@" + "ñ".repeat(31) + "." + "ñ".repeat(31) + "." + "ñ".repeat(31) + "."
            + "ñ".repeat(31) + "." + "ñ".repeat(31) + "." + "ñ".repeat(31) + "." + "ñ".repeat(29);
        assertEquals(254, wide.length());
        assertEquals(wide, Email.of(wide).value());
        assertInvalid("email", "length", "e-mail must have at most 254 characters", () -> Email.of(wide + "ñ"));
        // La parte local y cada etiqueta, en bytes: 32 «ñ» son 64 bytes; 33, 66.
        assertEquals("x.com", Email.of("ñ".repeat(32) + "@x.com").domain());
        assertValidation(() -> Email.of("ñ".repeat(33) + "@x.com"));
        assertEquals("a", Email.of("a@" + "ñ".repeat(31) + "b.com").localPart());
        assertValidation(() -> Email.of("a@" + "ñ".repeat(32) + ".com"));
    }

    @Test
    void lowerCaseDoesNotDependOnTheLocale() {
        // Con región turca «I».toLowerCase() daría «ı».
        assertEquals("info@izmir.com", Email.of("INFO@IZMIR.COM").value());
        assertEquals(Email.of("a@x.com"), new Email(" A@X.com "));
    }

    @Test
    void malformedUtf16IsNotAnAddress() {
        // Un sustituto suelto no se puede escribir en UTF-8. Go rechaza el análogo ("a\xed\xa0\x80@x.com",
        // «invalid utf-8 in address») con email/format; divergencia 20 de docs/correspondencias.md.
        for (String s : List.of("a\uD800@x.com", "a@x\uDC00.com", "john.doe\uD800@example.com", "a\uDBFF@x.com",
            "\uDC00a@x.com", "a@x.com\uD800", "a@\uDC00\uD800.com", "\uD800@x.com", "a@[192.168.0.1\uD800]")) {
            assertInvalid("email", "format", "invalid e-mail \"" + s + "\"", () -> Email.of(s));
        }
        assertEquals(Optional.empty(), MailAddrSpec.parseAddress("a\uD800@x.com"));
        // Un par bien formado sí es una dirección, como en Go 1.27.0: NewEmail("A😀B@Example.COM").
        Email e = Email.of("A😀B@Example.COM");
        assertEquals("a😀b@example.com", e.value());
        assertEquals("a😀b", e.localPart());
        assertEquals("example.com", e.domain());
        assertEquals("x😀.com", Email.of("a@x😀.com").domain());
        assertEquals("😀", Email.of("😀@x.com").localPart());
    }
}
