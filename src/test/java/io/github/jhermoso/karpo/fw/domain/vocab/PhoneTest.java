package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PhoneTest {

    @Test
    void phone() {
        Map<String, List<String>> cases = Map.of(
            "+34 600 111 222", List.of("34", "600111222"),
            "0034600111222", List.of("34", "600111222"),
            "+1 (212) 555-0100", List.of("1", "2125550100"),
            "+44 7911 123456", List.of("44", "7911123456"),
            "+351 912 345 678", List.of("351", "912345678"));
        cases.forEach((in, want) -> {
            Phone p = Phone.of(in);
            assertEquals(want, List.of(p.callingCode(), p.nationalNumber()), in);
        });
        assertEquals("+34600111222", Phone.of("600 111 222", "34").toString(), "default calling code");
        for (String bad : List.of("", "600111222", "+999 123456", "+34 12", "+34 600-abc")) {
            assertValidation(() -> Phone.of(bad));
        }
    }

    @Test
    void everyErrorCode() {
        assertInvalid("phone", "required", "phone number is required", () -> Phone.of("  "));
        assertInvalid("phone", "format", "invalid character in phone number \"+34 600-abc\"",
            () -> Phone.of("+34 600-abc"));
        assertInvalid("phone", "format", "international prefix (+ or 00) required in \" 600111222 \"",
            () -> Phone.of(" 600111222 "));
        assertInvalid("phone", "calling_code", "unknown country calling code in \"+999 123456\"",
            () -> Phone.of("+999 123456"));
        assertInvalid("phone", "calling_code", "unknown country calling code in \"+\"", () -> Phone.of("+"));
        assertInvalid("phone", "calling_code", "unknown calling code \"999\"", () -> Phone.of("600111222", "999"));
        assertInvalid("phone", "calling_code", "unknown calling code \"\"", () -> Phone.of("+34600111222", ""));
        assertInvalid("phone", "length", "invalid phone number length in \"+34 12\"", () -> Phone.of("+34 12"));
        assertInvalid("phone", "length", "invalid phone number length in \"+3412345678901234\"",
            () -> Phone.of("+3412345678901234"));
        assertThrows(NullPointerException.class, () -> Phone.of(null));
        assertThrows(NullPointerException.class, () -> Phone.of("+34600111222", null));
    }

    @Test
    void lengthBorders() {
        assertEquals("1234", Phone.of("+34 1234").nationalNumber(), "four national digits is the minimum");
        assertEquals("+341234567890123", Phone.of("+341234567890123").toString(), "fifteen digits in all is the maximum");
        assertEquals("1234", Phone.of("1234", "351").nationalNumber());
        assertInvalid("phone", "length", "invalid phone number length in \"123\"", () -> Phone.of("123", "351"));
        assertEquals("+351123456789012", Phone.of("123456789012", "351").toString());
        assertInvalid("phone", "length", "invalid phone number length in \"1234567890123\"",
            () -> Phone.of("1234567890123", "351"));
    }

    @Test
    void callingCodeIsNeverGuessedGreedily() {
        assertEquals("7", Phone.of("+7 495 123-45-67").callingCode());
        assertEquals("20", Phone.of("+20 2 1234567").callingCode());
        assertEquals("211", Phone.of("+211 1234567").callingCode());
        // 28 y 280 no están asignados; 2 tampoco.
        assertInvalid("phone", "calling_code", "unknown country calling code in \"+280 123456\"",
            () -> Phone.of("+280 123456"));
        // Con prefijo internacional, el prefijo por defecto no se usa.
        assertEquals("1", Phone.of("+1 212 555 0100", "34").callingCode());
        assertEquals("44", Phone.of("0044 7911 123456", "34").callingCode());
    }

    @Test
    void formattedTextAndEquality() {
        Phone p = Phone.of("+34 600.111.222");
        assertEquals("+34 600111222", p.formatted());
        assertEquals("+34600111222", p.toString());
        assertEquals(p, Phone.of("0034 (600) 111-222"));
        assertEquals(p, Phone.of("600111222", "34"));
        assertEquals(p.hashCode(), Phone.of("600111222", "34").hashCode());
        assertEquals(31 * "34".hashCode() + "600111222".hashCode(), p.hashCode());
        assertNotEquals(p, Phone.of("+34 600 111 223"));
        assertNotEquals(p, Phone.of("+351 600 111 222"), "same national number, another calling code");
        assertNotEquals(p, "+34600111222");
        assertFalse(p.equals(null));
    }
}
