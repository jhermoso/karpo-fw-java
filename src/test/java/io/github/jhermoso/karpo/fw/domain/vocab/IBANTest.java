package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class IBANTest {

    private static final String FORMAT = "IBAN must be a country code, 2 check digits and up to 30 letters or digits";

    @Test
    void iban() {
        for (String s : List.of("ES91 2100 0418 4502 0005 1332", "DE89370400440532013000",
            "GB82 WEST 1234 5698 7654 32", "fr1420041010050500013m02606")) {
            IBAN i = IBAN.of(s);
            assertEquals(' ', i.formatted().charAt(4), s);
        }
        IBAN i = IBAN.of("ES91 2100 0418 4502 0005 1332");
        assertEquals("ES9121000418450200051332", i.toString());
        assertEquals("ES", i.country(), "normalized form");
        for (String s : List.of("ES92 2100 0418 4502 0005 1332", "ES9", "12912100041845020005133X", "ES91-2100")) {
            assertValidation(() -> IBAN.of(s));
        }
    }

    @Test
    void everyErrorCode() {
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of(""));
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("ES9"));
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("12912100041845020005133X"));
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("ESX1 2100 0418 4502 0005 1332"));
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("ES91 2100 0418 4502 0005 133!"));
        assertInvalid("iban", "check_digit", "IBAN check digits do not match",
            () -> IBAN.of("ES92 2100 0418 4502 0005 1332"));
        assertThrows(NullPointerException.class, () -> IBAN.of(null));
    }

    @Test
    void lengthBorders() {
        // 15 es el mínimo (Noruega) y 34 el máximo.
        assertEquals("NO9386011117947", IBAN.of("NO93 8601 1117 947").value());
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("NO938601111794"));
        assertEquals(34, IBAN.of("LC31HEMM00010001001200120002301500").value().length());
        assertInvalid("iban", "format", FORMAT, () -> IBAN.of("LC95HEMM000100010012001200023015000"));
    }

    @Test
    void formattedAndText() {
        IBAN i = new IBAN(" es91\t2100 0418\n4502 0005 1332 ");
        assertEquals("ES9121000418450200051332", i.value());
        assertEquals("ES91 2100 0418 4502 0005 1332", i.formatted());
        assertEquals("NO93 8601 1117 947", IBAN.of("NO9386011117947").formatted());
        assertEquals(i, IBAN.of("ES9121000418450200051332"));
    }

    @Test
    void malformedUtf16IsNeverALetterOrADigit() {
        // La vista por bytes cambia un sustituto suelto por «?», que no valida (divergencia 20).
        for (String s : List.of("ES91 2100 0418 4502 0005 133\uD800", "ES91 2100 0418 4502 0005 1332\uDC00",
            "\uD800S91 2100 0418 4502 0005 1332", "ES9\uDC00 2100 0418 4502 0005 1332",
            "ES91 2100 0418 \uDC00\uD800 0005 1332")) {
            assertInvalid("iban", "format", FORMAT, () -> IBAN.of(s));
        }
    }
}
