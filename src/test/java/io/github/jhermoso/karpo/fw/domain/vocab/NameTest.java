package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NameTest {

    @Test
    void name() {
        Name n = Name.of("  Acme   Corporation ");
        assertEquals("Acme Corporation", n.toString());
        // La identidad es el texto.
        assertEquals(Name.of("Acme"), Name.of(" Acme "));
        assertTrue(Name.of("ACME").equalFold(Name.of("acme")));
        for (String bad : List.of("", "   ", "a\u0000b", "\u0000".repeat(201))) {
            assertValidation(() -> Name.of(bad));
        }
        Map<String, String> cases = Map.of(
            "juan DE LA fuente", "Juan de la Fuente", // las partículas se quedan en minúsculas
            "McDonald", "McDonald", // se conservan las mayúsculas internas
            "MARÍA JOSÉ", "María José",
            "o'neill", "O'neill",
            "de la Rosa", "De la Rosa"); // una partícula inicial se pone en mayúscula
        cases.forEach((in, want) -> assertEquals(want, Name.capitalizeWords(in), in));
    }

    @Test
    void everyErrorCode() {
        assertInvalid("name", "required", "name is required", () -> Name.of(""));
        assertInvalid("name", "required", "name is required", () -> Name.of(" \t\n "));
        assertInvalid("name", "length", "name must have at most 200 characters", () -> Name.of("a".repeat(201)));
        assertInvalid("name", "format", "name must not contain control characters", () -> Name.of("a\u0000b"));
        assertInvalid("name", "format", "name must not contain control characters", () -> Name.of("a\u0085b\u0001"));
        // La longitud se mira antes que los caracteres de control.
        assertInvalid("name", "length", "name must have at most 200 characters", () -> Name.of("\u0000".repeat(201)));
        assertThrows(NullPointerException.class, () -> Name.of(null));
    }

    @Test
    void lengthIsCountedInCodePointsAfterCollapsing() {
        assertEquals(200, Name.MAX_LENGTH);
        // «ñ» son 2 bytes y «😀» 2 unidades UTF-16: ninguna de las dos cuentas es la del límite.
        assertEquals("ñ".repeat(200), Name.of("ñ".repeat(200)).value());
        assertInvalid("name", "length", "name must have at most 200 characters", () -> Name.of("ñ".repeat(201)));
        assertEquals("😀".repeat(200), Name.of("😀".repeat(200)).value());
        assertInvalid("name", "length", "name must have at most 200 characters",
            () -> Name.of("😀".repeat(201)));
        // Los espacios que se colapsan no cuentan.
        assertEquals(200, Name.of("   " + "a".repeat(99) + "    " + "b".repeat(100) + "  ").value().length());
    }

    @Test
    void equalFoldUsesSimpleUnicodeFolding() {
        assertTrue(Name.of("ſal").equalFold(Name.of("SAL")), "long s folds with s");
        assertFalse(Name.of("ı").equalFold(Name.of("I")), "dotless i only equals itself");
        assertFalse(Name.of("Acme").equalFold(Name.of("Acme 2")));
    }

    @Test
    void capitalizeWordsEdges() {
        assertEquals("", Name.capitalizeWords(""));
        assertEquals("", Name.capitalizeWords("   "));
        assertEquals("Ana y Luis", Name.capitalizeWords("  ana   Y  luis "));
        assertEquals("Y", Name.capitalizeWords("y"));
        assertEquals("Vincent van Gogh", Name.capitalizeWords("VINCENT VAN GOGH"));
        assertEquals("O'Neill", Name.capitalizeWords("O'Neill"));
        assertEquals("ÉMile", Name.capitalizeWords("éMile"), "mixed case keeps the rest as written");
        assertEquals("Ñu", Name.capitalizeWords("ñu"));
        // Un carácter suplementario inicial no se parte: 𐐨 (U+10428) pasa a 𐐀 (U+10400).
        assertEquals("𐐀x", Name.capitalizeWords("𐐨x"));
        // Con región turca, la i no pasa a İ.
        assertEquals("Istanbul", Name.capitalizeWords("istanbul"));
        assertEquals("Iris", Name.capitalizeWords("IRIS"));
    }
}
