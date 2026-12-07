package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VocabTest {

    @Test
    void invalidCarriesOneFieldError() {
        assertEquals(List.of(new FieldError("f", "c", "m")), Vocab.invalid("f", "c", "m").errors());
    }

    @Test
    void quoteDoesNotEscape() {
        assertEquals("\"a\"b\n\"", Vocab.quote("a\"b\n"));
        assertEquals("\"\"", Vocab.quote(""));
    }

    @Test
    void words() {
        assertEquals(Set.of("AA", "BB", "CC"), Vocab.words(" AA BB  CC "));
        assertEquals(Set.of(), Vocab.words(""));
    }

    @Test
    void alnumIsUpperCaseAsciiLettersAndDigits() {
        assertTrue(Vocab.alnum("AZ09"));
        assertTrue(Vocab.alnum("A"));
        assertFalse(Vocab.alnum(""));
        // Los vecinos inmediatos de cada rango.
        for (String bad : List.of("@", "[", "/", ":", "a", "z", "Ñ", "A B", "A-")) {
            assertFalse(Vocab.alnum(bad), bad);
            assertFalse(Vocab.alnum("A" + bad), bad);
        }
    }

    @Test
    void lettersIsUpperCaseAsciiLetters() {
        assertTrue(Vocab.letters("AZ"));
        assertFalse(Vocab.letters(""));
        for (String bad : List.of("@", "[", "a", "1", "Ñ")) {
            assertFalse(Vocab.letters(bad), bad);
            assertFalse(Vocab.letters("A" + bad), bad);
        }
    }

    @Test
    void digitsIsAsciiDigits() {
        assertTrue(Vocab.digits("0123456789"));
        assertTrue(Vocab.digits("0"));
        assertTrue(Vocab.digits("9"));
        assertFalse(Vocab.digits(""));
        for (String bad : List.of("/", ":", "A", "٣", "1 2", "-1")) {
            assertFalse(Vocab.digits(bad), bad);
            assertFalse(Vocab.digits("1" + bad), bad);
        }
    }
}
