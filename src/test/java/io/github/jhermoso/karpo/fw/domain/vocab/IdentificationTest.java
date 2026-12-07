package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IdentificationTest {

    private static final CountryCode PT = CountryCode.of("PT");

    private record Case(DocumentKind kind, String number) {
    }

    @Test
    void identification() {
        List<Case> valid = List.of(
            new Case(DocumentKind.NATIONAL_ID, "12345678-z"),
            new Case(DocumentKind.RESIDENT_CARD, "X1234567L"),
            new Case(DocumentKind.TAX_ID, "12345678Z"),
            new Case(DocumentKind.TAX_ID, "X1234567L"),
            new Case(DocumentKind.TAX_ID, "A58818501"),
            new Case(DocumentKind.TAX_ID, "B12345674"),
            new Case(DocumentKind.TAX_ID, "Q2826000H"),
            new Case(DocumentKind.TAX_ID, "N0000000J"), // control 0 -> letra J
            new Case(DocumentKind.TAX_ID, "B00000000"),
            new Case(DocumentKind.SOCIAL_SECURITY, "281234567840"),
            new Case(DocumentKind.SOCIAL_SECURITY, "08 01234567 74"),
            new Case(DocumentKind.PASSPORT, "ab123456")); // se normaliza antes de validar
        for (Case c : valid) {
            Identification.of(c.kind(), CountryCode.SPAIN, c.number());
        }
        List<Case> invalid = List.of(
            new Case(DocumentKind.NATIONAL_ID, "12345678A"),
            new Case(DocumentKind.TAX_ID, "B12345675"),
            new Case(DocumentKind.TAX_ID, "Q28260008"), // Q exige letra
            new Case(DocumentKind.TAX_ID, "A5881850A"), // A exige dígito
            new Case(DocumentKind.SOCIAL_SECURITY, "281234567841"),
            new Case(DocumentKind.SOCIAL_SECURITY, "123-45-6789")); // formato de EE. UU.
        for (Case c : invalid) {
            assertValidation(() -> Identification.of(c.kind(), CountryCode.SPAIN, c.number()));
        }
        Identification id = Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "b-1234567-4");
        assertEquals("B12345674", id.number());
        assertEquals("ES/tax_id:B12345674", id.toString());
        // Los países sin reglas usan la regla genérica.
        Identification.of(DocumentKind.TAX_ID, PT, "123456789");
    }

    @Test
    void documentKindIsAnOpenSet() {
        assertEquals("national_id", DocumentKind.NATIONAL_ID.value());
        assertEquals("resident_card", DocumentKind.RESIDENT_CARD.value());
        assertEquals("tax_id", DocumentKind.TAX_ID.toString());
        assertEquals("passport", DocumentKind.PASSPORT.value());
        assertEquals("social_security", DocumentKind.SOCIAL_SECURITY.value());
        assertEquals("other", DocumentKind.OTHER.value());
        DocumentKind licence = new DocumentKind("driving_licence");
        assertEquals("PT/driving_licence:AB123", Identification.of(licence, PT, "ab-123").toString());
        assertEquals(DocumentKind.PASSPORT, new DocumentKind("passport"));
        assertThrows(NullPointerException.class, () -> new DocumentKind(null));
    }

    @Test
    void theErrorCodeIsTheKind() {
        assertInvalid("number", "national_id", "DNI must be 8 digits and a letter",
            () -> Identification.of(DocumentKind.NATIONAL_ID, CountryCode.SPAIN, "1234"));
        assertInvalid("number", "national_id", "DNI check letter does not match",
            () -> Identification.of(DocumentKind.NATIONAL_ID, CountryCode.SPAIN, "12345678A"));
        assertInvalid("number", "resident_card", "NIE must be X/Y/Z, 7 digits and a letter",
            () -> Identification.of(DocumentKind.RESIDENT_CARD, CountryCode.SPAIN, "A1234567L"));
        assertInvalid("number", "resident_card", "NIE check letter does not match",
            () -> Identification.of(DocumentKind.RESIDENT_CARD, CountryCode.SPAIN, "X1234567A"));
        assertInvalid("number", "tax_id", "NIF must have 9 characters",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "B1234567"));
        assertInvalid("number", "tax_id", "NIF K/L/M must be followed by 7 digits and a letter",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "KA234567L"));
        assertInvalid("number", "tax_id", "NIF check letter does not match",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "K1234567A"));
        assertInvalid("number", "tax_id", "CIF must be an entity letter, 7 digits and a check character",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "I12345674"));
        assertInvalid("number", "tax_id", "CIF check character must be the letter H",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "Q28260008"));
        assertInvalid("number", "tax_id", "CIF check character must be the digit 1",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "A5881850A"));
        assertInvalid("number", "tax_id", "CIF check character does not match",
            () -> Identification.of(DocumentKind.TAX_ID, CountryCode.SPAIN, "G12345679"));
        assertInvalid("number", "social_security", "NSS must have 12 digits",
            () -> Identification.of(DocumentKind.SOCIAL_SECURITY, CountryCode.SPAIN, "123-45-6789"));
        assertInvalid("number", "social_security", "NSS control digits do not match",
            () -> Identification.of(DocumentKind.SOCIAL_SECURITY, CountryCode.SPAIN, "281234567841"));
        assertInvalid("number", "passport", "document number must have 5 to 20 letters or digits",
            () -> Identification.of(DocumentKind.PASSPORT, CountryCode.SPAIN, "AB12"));
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, "A!"));
        assertInvalid("country", "required", "country is required",
            () -> Identification.of(DocumentKind.OTHER, null, "ABC"));
        assertThrows(NullPointerException.class, () -> Identification.of(null, PT, "ABC"));
        assertThrows(NullPointerException.class, () -> Identification.of(DocumentKind.OTHER, PT, null));
    }

    @Test
    void genericRuleBorders() {
        assertEquals("ABC", Identification.of(DocumentKind.OTHER, PT, "abc").number());
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, "ab"));
        assertEquals("ABCDE", Identification.of(DocumentKind.PASSPORT, PT, "abcde").number());
        assertInvalid("number", "passport", "document number must have 5 to 20 letters or digits",
            () -> Identification.of(DocumentKind.PASSPORT, PT, "abcd"));
        String twenty = "1".repeat(20);
        assertEquals(twenty, Identification.of(DocumentKind.OTHER, PT, twenty).number());
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, twenty + "1"));
        // La normalización propia no quita «/» ni «+».
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, "AB/1234"));
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, "AB+1234"));
        assertEquals("AB123456", new Identification(DocumentKind.OTHER, PT, " ab 12-34.56 ").number());
    }

    @Test
    void aRegisteredRuleReplacesTheGenericOne() {
        // El registro es global: este par país/tipo no lo usa ninguna otra prueba.
        CountryCode andorra = CountryCode.of("AD");
        DocumentKind kind = new DocumentKind("test_only_kind");
        assertEquals("ABC", Identification.of(kind, andorra, "abc").number(), "generic rule before registering");

        DocumentRules.register(andorra, kind,
            n -> n.startsWith("AD") ? Optional.empty() : Optional.of("must start with AD, got " + n));
        assertEquals("AD1", Identification.of(kind, andorra, "ad-1").number(), "the rule sees the normalized number");
        assertInvalid("number", "test_only_kind", "must start with AD, got ABC",
            () -> Identification.of(kind, andorra, "abc"));
        // Otro país u otro tipo siguen con la genérica.
        assertEquals("ABC", Identification.of(kind, PT, "abc").number());
        assertEquals("ABC", Identification.of(DocumentKind.OTHER, andorra, "abc").number());
        assertThrows(NullPointerException.class, () -> DocumentRules.register(andorra, kind, null));
        assertThrows(NullPointerException.class, () -> DocumentRules.register(null, kind, n -> Optional.empty()));
        assertThrows(NullPointerException.class, () -> DocumentRules.register(andorra, null, n -> Optional.empty()));
    }

    @Test
    void malformedUtf16IsNeverALetterOrADigit() {
        // La vista por bytes cambia un sustituto suelto por «?», que no valida (divergencia 20). Los
        // mensajes no citan esa vista.
        CountryCode es = CountryCode.of("ES");
        assertInvalid("number", "other", "document number must have 3 to 20 letters or digits",
            () -> Identification.of(DocumentKind.OTHER, PT, "AB\uD8001234"));
        assertInvalid("number", "passport", "document number must have 5 to 20 letters or digits",
            () -> Identification.of(DocumentKind.PASSPORT, PT, "AB1234\uDC00"));
        assertInvalid("number", "national_id", "DNI must be 8 digits and a letter",
            () -> Identification.of(DocumentKind.NATIONAL_ID, es, "1234567\uD800Z"));
        assertInvalid("number", "tax_id", "CIF check character must be the digit 4",
            () -> Identification.of(DocumentKind.TAX_ID, es, "B1234567\uD800"));
    }
}
