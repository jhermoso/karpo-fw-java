package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TagTest {

    @Test
    void tags() {
        TagSet s = TagSet.of("VIP", " vip ", "key  account", "b2b");
        assertEquals("b2b, key account, vip", s.toString());
        Tag vip = Tag.of("VIP");
        assertTrue(s.contains(vip));
        assertFalse(s.without(vip).contains(vip));
        assertEquals(2, s.without(vip).size());
        TagSet empty = TagSet.of();
        assertEquals(0, empty.size(), "an empty set is valid");
        assertValidation(() -> Tag.of("-bad"));
    }

    @Test
    void tagNormalizesAndValidates() {
        assertEquals(50, Tag.MAX_LENGTH);
        assertEquals("key account", Tag.of("  Key   ACCOUNT ").value());
        assertEquals("a-b_c.d e", Tag.of("A-b_C.d e").toString());
        assertEquals("1a", new Tag("1A").value());
        assertEquals("ñandú", Tag.of("ÑANDÚ").value());
        assertEquals("٣x", Tag.of("٣x").value(), "a non-ASCII decimal digit may start a tag");
        // Una letra suplementaria no se parte en dos mitades inválidas.
        assertEquals("𝒜b", Tag.of("𝒜b").value());
        assertEquals("a𝒜", Tag.of("a𝒜").value());
        // Con región turca «I».toLowerCase() daría «ı».
        assertEquals("vip", Tag.of("VIP").value());

        assertInvalid("tag", "required", "tag is required", () -> Tag.of(""));
        assertInvalid("tag", "required", "tag is required", () -> Tag.of("   "));
        assertEquals("ñ".repeat(50), Tag.of("ñ".repeat(50)).value());
        assertInvalid("tag", "length", "tag must have at most 50 characters", () -> Tag.of("ñ".repeat(51)));
        assertInvalid("tag", "format", "tag contains invalid characters: \"-bad\"", () -> Tag.of("-bad"));
        // El mensaje cita la entrada tal como llegó.
        assertInvalid("tag", "format", "tag contains invalid characters: \" A!B \"", () -> Tag.of(" A!B "));
        for (String bad : List.of("_a", ".a", "a/b", "a,b", "a\u0000")) {
            assertInvalid("tag", "format", "tag contains invalid characters: \"" + bad + "\"", () -> Tag.of(bad));
        }
        // La longitud se mira antes que el formato.
        assertInvalid("tag", "length", "tag must have at most 50 characters", () -> Tag.of("!".repeat(51)));
        assertThrows(NullPointerException.class, () -> Tag.of(null));
    }

    @Test
    void tagSetReportsOnlyTheFirstInvalidLabel() {
        assertInvalid("tag", "format", "tag contains invalid characters: \"-one\"",
            () -> TagSet.of("ok", "-one", "", "-two"));
    }

    @Test
    void tagSetIsSortedByCodePointAndHasNoDuplicates() {
        // U+FF41 (BMP alto) va antes que U+1D49C (suplementario): por punto de código, no por UTF-16.
        TagSet s = TagSet.of("\uD835\uDC9C", "\uFF41", "b", "a", "B");
        assertEquals(List.of(Tag.of("a"), Tag.of("b"), Tag.of("\uFF41"), Tag.of("\uD835\uDC9C")), s.tags());
        assertEquals(4, s.size());
        assertThrows(UnsupportedOperationException.class, () -> s.tags().add(Tag.of("z")));
        TagSet highFirst = TagSet.ofTags(List.of(Tag.of("a\uD835\uDC9C"), Tag.of("a\uFF41")));
        assertEquals("a\uFF41, a\uD835\uDC9C", highFirst.toString());
    }

    @Test
    void tagSetWithWithoutAndEquality() {
        TagSet ab = TagSet.of("a", "b");
        TagSet abc = ab.with(Tag.of("c"));
        assertEquals("a, b, c", abc.toString());
        assertEquals("a, b", ab.toString(), "with returns a new set");
        assertEquals(ab, ab.with(Tag.of("a")), "adding a present tag changes nothing");
        assertEquals(TagSet.of("0", "a", "b"), ab.with(Tag.of("0")), "the new tag takes its place in order");
        assertEquals(ab, abc.without(Tag.of("c")));
        assertEquals(abc, abc.without(Tag.of("zz")));
        assertEquals("a, b, c", abc.toString(), "without returns a new set");
        assertThrows(UnsupportedOperationException.class, () -> abc.without(Tag.of("a")).tags().add(Tag.of("z")));

        assertEquals(ab, TagSet.of("b", "a", "A"));
        assertEquals(ab.hashCode(), TagSet.of("b", "a").hashCode());
        assertEquals(List.of(Tag.of("a"), Tag.of("b")).hashCode(), ab.hashCode());
        assertNotEquals(ab, abc);
        assertNotEquals(ab, ab.tags());
        assertFalse(ab.equals(null));

        assertEquals(TagSet.EMPTY, TagSet.of());
        assertEquals(TagSet.EMPTY, TagSet.ofTags(List.of()));
        assertEquals(0, TagSet.EMPTY.size());
        assertEquals("", TagSet.EMPTY.toString());
        assertEquals(List.of(), TagSet.EMPTY.tags());
        assertFalse(TagSet.EMPTY.contains(Tag.of("a")));
        assertEquals("a", TagSet.EMPTY.with(Tag.of("a")).toString());
    }
}
