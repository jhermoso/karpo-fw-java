package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ContextTest {

    private static final Context.Key<String> ACTOR = Context.Key.of("actor");
    private static final Context.Key<Integer> DEPTH = Context.Key.of("depth");

    @Test
    void rootIsEmptyAndShared() {
        assertSame(Context.root(), Context.root());
        assertEquals(Optional.empty(), Context.root().get(ACTOR));
    }

    @Test
    void derivingDoesNotAlterTheOriginal() {
        Context parent = Context.root().with(ACTOR, "ana");
        Context child = parent.with(DEPTH, 1);
        assertNotSame(parent, child);
        assertEquals(Optional.of("ana"), parent.get(ACTOR));
        assertEquals(Optional.empty(), parent.get(DEPTH), "the parent does not see the child's value");
        assertEquals(Optional.of("ana"), child.get(ACTOR), "the child looks towards the root");
        assertEquals(Optional.of(1), child.get(DEPTH));
        assertEquals(Optional.empty(), Context.root().get(ACTOR), "the root never changes");
    }

    @Test
    void aValueRedefinedInAChildShadowsTheParent() {
        Context parent = Context.root().with(ACTOR, "ana");
        Context child = parent.with(DEPTH, 1).with(ACTOR, "luis");
        assertEquals(Optional.of("luis"), child.get(ACTOR));
        assertEquals(Optional.of("ana"), parent.get(ACTOR));
        assertEquals(Optional.of(1), child.get(DEPTH));
    }

    @Test
    void twoKeysWithTheSameNameAreDifferentKeys() {
        Context.Key<String> other = Context.Key.of("actor");
        assertNotEquals(ACTOR, other);
        Context ctx = Context.root().with(ACTOR, "ana");
        assertEquals(Optional.empty(), ctx.get(other));
        assertEquals("actor", other.name());
        assertEquals("actor", other.toString());
    }

    @Test
    void nullsAreRejected() {
        assertThrows(NullPointerException.class, () -> Context.root().with(null, "x"));
        assertThrows(NullPointerException.class, () -> Context.root().with(ACTOR, null));
        assertThrows(NullPointerException.class, () -> Context.root().get(null));
        assertThrows(NullPointerException.class, () -> Context.Key.of(null));
    }
}
