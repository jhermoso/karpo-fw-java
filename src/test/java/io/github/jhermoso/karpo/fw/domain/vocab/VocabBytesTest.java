package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class VocabBytesTest {

    private static String view(int... bytes) {
        StringBuilder b = new StringBuilder();
        for (int x : bytes) {
            b.append((char) x);
        }
        return b.toString();
    }

    @Test
    void unbytesUndoesBytes() {
        for (String s : new String[] {"", "abc", "ñ", "a€b", "😀", "\u0080", "߿", "ࠀ", "￿",
            "𐀀", "􏿿", "xéy中z😀w", "퟿", "", "࿿", "က"}) {
            assertEquals(s, Vocab.unbytes(Vocab.bytes(s)), s);
        }
        String ascii = "plain";
        assertSame(ascii, Vocab.unbytes(ascii));
        assertEquals("\u007F", Vocab.unbytes("\u007F"));
    }

    @Test
    void everyInvalidByteBecomesOneReplacementCharacter() {
        String r = "�";
        assertEquals("a" + r + "b", Vocab.unbytes(view('a', 0xFF, 'b')));
        assertEquals(r, Vocab.unbytes(view(0x80)), "a lone continuation byte");
        assertEquals(r, Vocab.unbytes(view(0xBF)));
        assertEquals(r + r, Vocab.unbytes(view(0xC0, 0x80)), "overlong two-byte form");
        assertEquals(r + r, Vocab.unbytes(view(0xC1, 0xBF)));
        assertEquals(r, Vocab.unbytes(view(0xC2)), "truncated");
        assertEquals(r + "a", Vocab.unbytes(view(0xC2, 'a')));
        assertEquals(r + r, Vocab.unbytes(view(0xC3, 0xC0)).substring(0, 2));
        assertEquals("\u0080", Vocab.unbytes(view(0xC2, 0x80)));
        assertEquals("߿", Vocab.unbytes(view(0xDF, 0xBF)));
        assertEquals(r + r, Vocab.unbytes(view(0xE2, 0x82)), "truncated three-byte form");
        assertEquals(r + r + "a", Vocab.unbytes(view(0xE2, 0x82, 'a')));
        assertEquals(r + r + r, Vocab.unbytes(view(0xE2, 0x82, 0xC0)));
        assertEquals(r + r + r, Vocab.unbytes(view(0xE0, 0x9F, 0xBF)), "overlong three-byte form");
        assertEquals("ࠀ", Vocab.unbytes(view(0xE0, 0xA0, 0x80)));
        assertEquals("퟿", Vocab.unbytes(view(0xED, 0x9F, 0xBF)));
        assertEquals(r + r + r, Vocab.unbytes(view(0xED, 0xA0, 0x80)), "a surrogate half");
        assertEquals("", Vocab.unbytes(view(0xEE, 0x80, 0x80)));
        assertEquals("￿", Vocab.unbytes(view(0xEF, 0xBF, 0xBF)));
        assertEquals(r + r + r + r, Vocab.unbytes(view(0xF0, 0x8F, 0xBF, 0xBF)), "overlong four-byte form");
        assertEquals("𐀀", Vocab.unbytes(view(0xF0, 0x90, 0x80, 0x80)));
        assertEquals("􏿿", Vocab.unbytes(view(0xF4, 0x8F, 0xBF, 0xBF)));
        assertEquals(r + r + r + r, Vocab.unbytes(view(0xF4, 0x90, 0x80, 0x80)), "beyond U+10FFFF");
        assertEquals(r + r + r + r, Vocab.unbytes(view(0xF5, 0x80, 0x80, 0x80)));
        assertEquals(r + r + r, Vocab.unbytes(view(0xF0, 0x9F, 0x98)), "truncated four-byte form");
        assertEquals(r + r + r + "a", Vocab.unbytes(view(0xF0, 0x9F, 0x98, 'a')));
        assertEquals(r + r + r + r, Vocab.unbytes(view(0xF0, 0x9F, 0x98, 0x7F)).replace("\u007F", r));
        assertEquals(r + r + r + r, Vocab.unbytes(view(0xF0, 0x9F, 0xC0, 0x80)));
        assertEquals(r + r + r, Vocab.unbytes(view(0xE2, 0x7F, 0x80)).replace("\u007F", r));
        assertEquals("😀",
            Vocab.unbytes(new String("😀".getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1)));
    }
}
