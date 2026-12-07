package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class TextTest {

    @Test
    void descriptionAndRemark() {
        Description d = Description.of("  IVA   general ");
        assertEquals("IVA general", d.toString());
        assertEquals("ok", Description.of("ok").value(), "no arbitrary 3-character minimum");
        assertValidation(() -> Description.of("\u0000".repeat(201)));
        // El Remark cero de Go («ausente, sin texto por defecto») no existe: la ausencia es Optional.empty().
    }

    @Test
    void descriptionErrorCodes() {
        assertEquals(200, Description.MAX_LENGTH);
        assertInvalid("description", "required", "description is required", () -> Description.of(""));
        assertInvalid("description", "required", "description is required", () -> Description.of("  \t "));
        assertInvalid("description", "length", "description is too long", () -> Description.of("ñ".repeat(201)));
        assertInvalid("description", "format", "description must not contain control characters",
            () -> Description.of("a\u0007b"));
        assertInvalid("description", "length", "description is too long", () -> Description.of("\u0000".repeat(201)));
        assertEquals("ñ".repeat(200), new Description(" " + "ñ".repeat(200) + " ").value());
        assertThrows(NullPointerException.class, () -> Description.of(null));
    }

    @Test
    void remark() {
        assertEquals(1000, Remark.MAX_LENGTH);
        Remark r = Remark.of("  entregar   por la tarde ");
        assertEquals("entregar por la tarde", r.toString());
        assertEquals(r, new Remark("entregar por la tarde"));
        assertEquals("ñ".repeat(1000), Remark.of("ñ".repeat(1000)).value());
        assertInvalid("remark", "required", "remark is required", () -> Remark.of(" "));
        assertInvalid("remark", "length", "remark is too long", () -> Remark.of("ñ".repeat(1001)));
        assertInvalid("remark", "format", "remark must not contain control characters", () -> Remark.of("a\u001Bb"));
        assertThrows(NullPointerException.class, () -> Remark.of(null));
    }

    @Test
    void malformedUtf16PassesThroughFreeText() {
        // Divergencia 20 de docs/correspondencias.md: el texto libre no mira la codificación, igual que
        // Go acepta NewName("Ana\xed\xa0\x80"). El sustituto suelto se conserva y cuenta como un carácter.
        assertEquals("a\uDC00b c", Description.of(" a\uDC00b  c ").value());
        assertEquals("\uDC00\uD800", Remark.of("\uDC00\uD800").value());
        assertEquals("ana\uD800 garcía", Name.of("ana\uD800 garcía").value());
        assertEquals("\uD800".repeat(200), Description.of("\uD800".repeat(200)).value());
        assertInvalid("description", "length", "description is too long", () -> Description.of("\uD800".repeat(201)));
        // Lo que tiene un alfabeto cerrado lo rechaza, citando lo recibido.
        assertInvalid("tag", "format", "tag contains invalid characters: \"urg\uD800ente\"", () -> Tag.of("urg\uD800ente"));
        assertInvalid("phone", "format", "invalid character in phone number \"+34 612 345 67\uD800\"",
            () -> Phone.of("+34 612 345 67\uD800"));
        assertInvalid("date", "format", "expected YYYY-MM-DD, got \"2026-12-0\uD800\"", () -> Date.parse("2026-12-0\uD800"));
        assertInvalid("country", "iso3166", "unknown ISO 3166-1 country \"E\uD800\"", () -> CountryCode.of("E\uD800"));
        assertValidation(() -> Decimals.parse("12\uD800.5"));
    }
}
