package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Fixtures.InvoiceNo;
import io.github.jhermoso.karpo.fw.domain.Fixtures.LineNo;
import io.github.jhermoso.karpo.fw.domain.Fixtures.OrderId;
import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import org.junit.jupiter.api.Test;

class IdentifierTest {

    @Test
    void typedIdentifiers() {
        PartyId id = new PartyId(UUID.generate());
        // La ida y vuelta JSON de Go queda pendiente de la capa de serialización: aquí, por texto.
        PartyId back = new PartyId(UUID.parse(id.toString()));
        assertEquals(id, back);

        assertInstanceOf(UUIDBacked.class, id);
        assertInstanceOf(LongBacked.class, new InvoiceNo(42));
        assertEquals("42", new InvoiceNo(42).toString());
        assertTrue(new InvoiceNo(0).isZero());
    }

    @Test
    void uuidIdentifierEqualsByExactClassAndValue() {
        UUID u = UUID.generate();
        PartyId a = new PartyId(u);
        assertEquals(a, new PartyId(u));
        assertEquals(a.hashCode(), new PartyId(u).hashCode());
        assertEquals(u.hashCode(), a.hashCode());
        assertNotEquals(a, new PartyId(UUID.generate()));
        assertNotEquals(a, new OrderId(u), "same value, different class");
        assertNotEquals(a, u);
        assertFalse(a.equals(null));
        assertEquals(u, a.baseUuid());
        assertEquals(u.toString(), a.toString());
        assertFalse(a.isZero());
        assertTrue(new PartyId(UUID.NIL).isZero());
        assertThrows(NullPointerException.class, () -> new PartyId(null));
    }

    @Test
    void longIdentifierEqualsByExactClassAndValue() {
        InvoiceNo a = new InvoiceNo(42);
        assertEquals(a, new InvoiceNo(42));
        assertEquals(a.hashCode(), new InvoiceNo(42).hashCode());
        assertEquals(Long.hashCode(42), a.hashCode());
        assertNotEquals(a, new InvoiceNo(43));
        assertNotEquals(a, new LineNo(42), "same value, different class");
        assertNotEquals(a, 42L);
        assertFalse(a.equals(null));
        assertEquals(42, a.baseLong());
        assertFalse(a.isZero());
        assertEquals("-7", new InvoiceNo(-7).toString());
    }

    @Test
    void longId() {
        LongID id = new LongID(42);
        assertEquals("42", id.toString());
        assertEquals(42, id.baseLong());
        assertFalse(id.isZero());
        assertTrue(new LongID(0).isZero());
        assertEquals(new LongID(42), id);
        assertEquals("-1", new LongID(-1).toString());
    }
}
