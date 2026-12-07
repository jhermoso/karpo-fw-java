package io.github.jhermoso.karpo.fw.domain.traits;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ActivationTest {

    @Test
    void activation() {
        Contract c = Samples.contract();
        Activatable activatable = c;
        assertTrue(activatable.isActive(), "a new activation must be active (C# default)");
        assertFalse(c.activation.activate(), "activating an active aggregate is not a change");
        assertTrue(c.activation.isActive());
        assertTrue(c.activation.deactivate(), "deactivation must report only real transitions");
        assertFalse(activatable.isActive());
        assertFalse(c.activation.deactivate());
        assertFalse(c.activation.isActive());
        assertFalse(Activation.restored(false).isActive(), "restored state");
        assertTrue(Activation.restored(true).isActive(), "restored state");
    }

    @Test
    void activateReportsTheTransitionFromInactive() {
        Activation a = Activation.restored(false);
        assertTrue(a.activate());
        assertTrue(a.isActive());
        assertFalse(a.activate());
    }
}
