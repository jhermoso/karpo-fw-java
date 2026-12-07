package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertErrors;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActorAndFactReferenceTest {

    @Test
    void actorAndFactReference() {
        assertTrue(Actor.SYSTEM.isSystem());
        Actor a = Actor.of(UUID.generate(), " Ana ");
        assertFalse(a.isSystem());
        assertEquals("Ana", a.name());
        assertValidation(() -> Actor.of(UUID.NIL, "x"));

        FactReference f = FactReference.of(UUID.generate(), " invoice ");
        assertEquals("INVOICE", f.typeCode());
    }

    @Test
    void systemActor() {
        assertEquals(UUID.NIL, Actor.SYSTEM.partyId());
        assertEquals("System", Actor.SYSTEM.name());
        assertEquals("System", Actor.SYSTEM.toString());
    }

    @Test
    void actorErrorsAccumulate() {
        UUID id = UUID.generate();
        assertInvalid("partyId", "required", "party id is required", () -> Actor.of(UUID.NIL, "x"));
        assertInvalid("partyId", "required", "party id is required", () -> Actor.of(null, "x"));
        assertInvalid("name", "required", "actor name is required", () -> Actor.of(id, "   "));
        assertErrors(List.of(
                new FieldError("partyId", "required", "party id is required"),
                new FieldError("name", "required", "actor name is required")),
            () -> Actor.of(UUID.NIL, ""));
        assertThrows(NullPointerException.class, () -> Actor.of(id, null));
    }

    @Test
    void actorEqualityAndText() {
        UUID id = UUID.parse("0190a5f4-abcd-7000-8000-00000000000f");
        Actor ana = Actor.of(id, "Ana");
        assertEquals(id, ana.partyId());
        assertEquals("Ana (0190a5f4-abcd-7000-8000-00000000000f)", ana.toString());
        assertEquals(ana, Actor.of(id, "  Ana "));
        assertEquals(ana.hashCode(), Actor.of(id, "Ana").hashCode());
        assertEquals(31 * id.hashCode() + "Ana".hashCode(), ana.hashCode());
        assertNotEquals(ana, Actor.of(id, "Luis"));
        assertNotEquals(ana, Actor.of(UUID.generate(), "Ana"));
        assertNotEquals(ana, "Ana");
        assertFalse(ana.equals(null));
        // El nombre no se colapsa por dentro: sólo se recorta.
        assertEquals("Ana  María", Actor.of(id, " Ana  María ").name());
    }

    @Test
    void factReferenceValidatesAndNormalizes() {
        UUID id = UUID.parse("0190a5f4-abcd-7000-8000-00000000000f");
        FactReference f = new FactReference(id, " delivery_note ");
        assertEquals(id, f.factId());
        assertEquals("DELIVERY_NOTE", f.typeCode());
        assertEquals("DELIVERY_NOTE:0190a5f4-abcd-7000-8000-00000000000f", f.toString());
        assertEquals(f, FactReference.of(id, "Delivery_Note"));
        // Con región turca «i».toUpperCase() daría «İ».
        assertEquals("INVOICE", FactReference.of(id, "invoice").typeCode());

        assertInvalid("factId", "required", "fact id is required", () -> FactReference.of(UUID.NIL, "x"));
        assertInvalid("factId", "required", "fact id is required", () -> FactReference.of(null, "x"));
        assertInvalid("factTypeCode", "required", "fact type code is required", () -> FactReference.of(id, "  "));
        assertErrors(List.of(
                new FieldError("factId", "required", "fact id is required"),
                new FieldError("factTypeCode", "required", "fact type code is required")),
            () -> FactReference.of(UUID.NIL, ""));
        assertThrows(NullPointerException.class, () -> FactReference.of(id, null));
    }

    @Test
    void factTypeCodeLengthIsCountedInBytes() {
        UUID id = UUID.generate();
        assertEquals(50, FactReference.MAX_TYPE_CODE);
        assertEquals("A".repeat(50), FactReference.of(id, "a".repeat(50)).typeCode());
        assertInvalid("factTypeCode", "length", "fact type code must have at most 50 characters",
            () -> FactReference.of(id, "a".repeat(51)));
        // 25 «Ñ» son 50 bytes; 26 son 52 bytes aunque sólo sean 26 caracteres.
        assertEquals("Ñ".repeat(25), FactReference.of(id, "ñ".repeat(25)).typeCode());
        assertInvalid("factTypeCode", "length", "fact type code must have at most 50 characters",
            () -> FactReference.of(id, "ñ".repeat(26)));
    }
}
