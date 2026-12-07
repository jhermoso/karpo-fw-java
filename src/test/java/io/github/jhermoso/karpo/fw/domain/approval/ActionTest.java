package io.github.jhermoso.karpo.fw.domain.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActionTest {

    @Test
    void parseAcceptsThreeLowercaseSegments() {
        assertEquals(new Action("purchases.supplier.block"), Action.parse("purchases.supplier.block"));
        assertEquals("a1_.b_2.c", Action.parse("a1_.b_2.c").value());
        assertEquals("z.z.z", Action.parse("z.z.z").toString());
        assertEquals("a.a.a", Action.parse("a.a.a").value());
    }

    @Test
    void parseRejectsAnotherNumberOfSegments() {
        for (String s : new String[] {"", "block", "a.b", "a.b.c.d", "a.b.c."}) {
            ValidationException e = assertThrows(ValidationException.class, () -> Action.parse(s));
            assertEquals("validation failed: action \"" + s + "\" must be {context}.{resource}.{verb}", e.getMessage());
            assertTrue(e.errors().isEmpty());
        }
    }

    @Test
    void parseRejectsAnInvalidSegmentAndNamesIt() {
        String[][] cases = {
            {"a..c", ""}, {".b.c", ""}, {"a.b.", ""}, {"A.b.c", "A"}, {"a.1b.c", "1b"}, {"a.b.c-d", "c-d"},
            {"a.b.cD", "cD"}, {"a._b.c", "_b"}, {"a.b.ñ", "ñ"}, {"a.b.c d", "c d"}, {"a.{b.c", "{b"}, {"a.`b.c", "`b"},
            {"a.b{.c", "b{"}, {"a.b`.c", "b`"}, {"a.b/.c", "b/"}, {"a.b:.c", "b:"},
        };
        for (String[] c : cases) {
            ValidationException e = assertThrows(ValidationException.class, () -> Action.parse(c[0]));
            assertEquals("validation failed: action \"" + c[0] + "\" has an invalid segment \"" + c[1] + "\"",
                    e.getMessage());
        }
        assertEquals("validation failed: action \"a.\\\"b.c\" has an invalid segment \"\\\"b\"",
                assertThrows(ValidationException.class, () -> Action.parse("a.\"b.c")).getMessage());
    }

    @Test
    void segmentBoundaries() {
        assertTrue(Action.validSegment("a"));
        assertTrue(Action.validSegment("z"));
        assertTrue(Action.validSegment("a0"));
        assertTrue(Action.validSegment("a9"));
        assertTrue(Action.validSegment("az"));
        assertTrue(Action.validSegment("a_"));
        assertFalse(Action.validSegment(""));
        assertFalse(Action.validSegment("0a"));
        assertFalse(Action.validSegment("_a"));
    }

    @Test
    void theConstructorDoesNotValidate() {
        assertEquals("not an action", new Action("not an action").value());
        assertThrows(NullPointerException.class, () -> new Action(null));
        assertThrows(NullPointerException.class, () -> Action.parse(null));
    }

    @Test
    void segments() {
        assertEquals(Optional.of(new Action.Segments("purchases", "supplier", "block")),
                new Action("purchases.supplier.block").segments());
        assertEquals(Optional.of(new Action.Segments("a", "b", "c.d")), new Action("a.b.c.d").segments(),
                "split with a limit of three, as Go does");
        assertEquals(Optional.of(new Action.Segments("", "", "")), new Action("..").segments());
        assertEquals(Optional.empty(), new Action("a.b").segments());
        assertEquals(Optional.empty(), new Action("block").segments());
        assertEquals(Optional.empty(), new Action("").segments());
    }
}
