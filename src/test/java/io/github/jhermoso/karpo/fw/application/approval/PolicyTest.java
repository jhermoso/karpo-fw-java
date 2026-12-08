package io.github.jhermoso.karpo.fw.application.approval;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PolicyTest {

    @Test
    void policies() {
        Action action = Action.parse("purchases.supplier.block");
        assertFalse(Policy.never().requires(Context.root(), UUID.generate(), action));
        Policy f = Policy.fixed(Set.of(action));
        assertTrue(f.requires(Context.root(), UUID.generate(), action));
        assertFalse(f.requires(Context.root(), UUID.generate(), Action.parse("purchases.supplier.unblock")));
    }
}
