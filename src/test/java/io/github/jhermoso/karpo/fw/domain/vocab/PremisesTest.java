package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertErrors;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import java.util.List;
import org.junit.jupiter.api.Test;

class PremisesTest {

    private static final Premises NONE = new Premises("", "", "", "", "", "", "");

    @Test
    void premises() {
        Premises p = new Premises(" 5 ", "bis", "2", "A", "B", " 3 ", "izquierda").normalized("address");
        assertEquals("5 bis, bloque 2, portal A, escalera B, planta 3, puerta izquierda", p.toString());
        assertEquals("planta 3, puerta B", new Premises("", "", "", "", "", "3", "B").toString(),
            "pieces without a number");
        assertTrue(NONE.isZero());
        assertFalse(p.isZero());
        assertEquals("", NONE.toString());

        assertInvalid("address.floor", "length", "too long",
            () -> new Premises("", "", "", "", "", "the third one", "").normalized("address"));
        assertEquals("1234567890", new Premises("", "", "", "", "", "", "1234567890").normalized("").door(),
            "ten characters fit");
    }

    @Test
    void isZeroLooksAtEveryPiece() {
        assertFalse(new Premises("x", "", "", "", "", "", "").isZero());
        assertFalse(new Premises("", "x", "", "", "", "", "").isZero());
        assertFalse(new Premises("", "", "x", "", "", "", "").isZero());
        assertFalse(new Premises("", "", "", "x", "", "", "").isZero());
        assertFalse(new Premises("", "", "", "", "x", "", "").isZero());
        assertFalse(new Premises("", "", "", "", "", "x", "").isZero());
        assertFalse(new Premises("", "", "", "", "", "", "x").isZero());
        // El constructor no normaliza: un espacio es una pieza dada.
        assertFalse(new Premises(" ", "", "", "", "", "", "").isZero());
        assertTrue(new Premises(" ", "", "", "", "", "", "").normalized().isZero());
    }

    @Test
    void normalizedCollapsesEveryPieceAndNamesEachField() {
        Premises p = new Premises(" km  12,5 ", " bis ", " 2  b ", " A ", " B ", " 3 ", " izq ").normalized();
        assertEquals(new Premises("km 12,5", "bis", "2 b", "A", "B", "3", "izq"), p);
        assertEquals(10, Premises.MAX_PIECE);

        String eleven = "ñ".repeat(11);
        assertErrors(List.of(
                new FieldError("number", "length", "too long"),
                new FieldError("numberQualifier", "length", "too long"),
                new FieldError("block", "length", "too long"),
                new FieldError("portal", "length", "too long"),
                new FieldError("staircase", "length", "too long"),
                new FieldError("floor", "length", "too long"),
                new FieldError("door", "length", "too long")),
            () -> new Premises(eleven, eleven, eleven, eleven, eleven, eleven, eleven).normalized());
        assertErrors(List.of(
                new FieldError("a.b.number", "length", "too long"),
                new FieldError("a.b.door", "length", "too long")),
            () -> new Premises(eleven, "", "", "", "", "", eleven).normalized("a.b"));
        // Diez caracteres de dos bytes caben: se cuentan caracteres.
        String ten = "ñ".repeat(10);
        assertEquals(ten, new Premises(ten, ten, ten, ten, ten, ten, ten).normalized("x").number());
    }

    @Test
    void rendering() {
        assertEquals("5", new Premises("5", "", "", "", "", "", "").toString());
        assertEquals("bis", new Premises("", "bis", "", "", "", "", "").toString());
        assertEquals("5, puerta B", new Premises("5", "", "", "", "", "", "B").toString());
        assertEquals("bloque 2", new Premises("", "", "2", "", "", "", "").toString());
        assertEquals("portal A, escalera B", new Premises("", "", "", "A", "B", "", "").toString());
    }

    @Test
    void nullPiecesAreRejected() {
        assertThrows(NullPointerException.class, () -> new Premises(null, "", "", "", "", "", ""));
        assertThrows(NullPointerException.class, () -> new Premises("", null, "", "", "", "", ""));
        assertThrows(NullPointerException.class, () -> new Premises("", "", null, "", "", "", ""));
        assertThrows(NullPointerException.class, () -> new Premises("", "", "", null, "", "", ""));
        assertThrows(NullPointerException.class, () -> new Premises("", "", "", "", null, "", ""));
        assertThrows(NullPointerException.class, () -> new Premises("", "", "", "", "", null, ""));
        assertThrows(NullPointerException.class, () -> new Premises("", "", "", "", "", "", null));
    }
}
