package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Account;
import io.github.jhermoso.karpo.fw.domain.Fixtures.Contact;
import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import org.junit.jupiter.api.Test;

class EntityTest {

    @Test
    void rejectsZeroIdentityAndComparesByTypeAndId() {
        assertThrows(InvalidIdentityException.class, () -> new Account(new PartyId(UUID.NIL)), "zero identity must be rejected");

        UUID u = UUID.generate();
        Account a1 = new Account(new PartyId(u));
        Account a2 = new Account(new PartyId(u));
        Account a3 = new Account(new PartyId(UUID.generate()));
        assertTrue(Entity.sameIdentity(a1, a2));
        assertFalse(Entity.sameIdentity(a1, a3));
        assertFalse(Entity.sameIdentity(a1, null));
        // El «nil tipado» de Go no existe en Java; el caso null sí, en los dos lados.
        assertFalse(Entity.sameIdentity(null, a1));
        assertFalse(Entity.sameIdentity(null, null));
    }

    @Test
    void sameIdentityNeedsTheSameConcreteClass() {
        PartyId id = new PartyId(UUID.generate());
        assertFalse(Entity.sameIdentity(new Account(id), new Contact(id)));
        assertTrue(Entity.sameIdentity(new Contact(id), new Contact(id)));
    }

    @Test
    void zeroIdentityMessageNamesTheIdentifierClass() {
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class, () -> new Contact(new PartyId(UUID.NIL)));
        assertEquals("invalid identity: " + PartyId.class.getName() + " must not be zero", e.getMessage());
    }

    @Test
    void nullIdentityHasNoClassToName() {
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class, () -> new Contact(null));
        assertEquals("invalid identity: identifier must not be zero", e.getMessage());
    }

    @Test
    void idIsTheOneGiven() {
        PartyId id = new PartyId(UUID.generate());
        assertSame(id, new Contact(id).id());
    }
}
