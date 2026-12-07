package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Account;
import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import org.junit.jupiter.api.Test;

class FactoryTest {

    @Test
    void factoryFunc() {
        // FactoryFunc de Go desaparece: una lambda ya es la interfaz.
        Factory<Account, PartyId> f = (ctx, id) -> new Account(id);
        PartyId id = new PartyId(UUID.generate());
        Account acc = f.create(Context.root(), id);
        assertNotNull(acc);
        assertEquals(id, acc.id());
    }
}
