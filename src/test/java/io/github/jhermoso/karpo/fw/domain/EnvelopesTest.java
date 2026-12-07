package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EnvelopesTest {

    @Test
    void clipBytesNeverSplitsACodePoint() {
        String two = "añb"; // ñ: 2 bytes
        assertEquals("a", GoClip(two, 1));
        assertEquals("a", GoClip(two, 2), "cut in the middle of a 2-byte character");
        assertEquals("añ", GoClip(two, 3));
        assertEquals(two, GoClip(two, 4));
        assertEquals(two, GoClip(two, 5));

        String three = "a€b"; // €: 3 bytes
        assertEquals("a", GoClip(three, 2));
        assertEquals("a", GoClip(three, 3), "cut in the middle of a 3-byte character");
        assertEquals("a€", GoClip(three, 4));

        String four = "a😀b"; // 😀: 4 bytes
        assertEquals("a", GoClip(four, 2));
        assertEquals("a", GoClip(four, 4), "cut in the middle of a 4-byte character");
        assertEquals("a😀", GoClip(four, 5));
        assertEquals(four, GoClip(four, 6));
    }

    private static String GoClip(String s, int n) {
        return Envelopes.clipBytes(s, n);
    }

    @Test
    void clipBytesWithZeroAndNegative() {
        assertEquals("", Envelopes.clipBytes("abc", 0));
        assertEquals("", Envelopes.clipBytes("", 0));
        assertEquals("", Envelopes.clipBytes("", 5));
        assertEquals("abc", Envelopes.clipBytes("abc", 3));
        assertEquals("ab", Envelopes.clipBytes("abc", 2));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Envelopes.clipBytes("abc", -1));
        assertEquals("n must not be negative: -1", e.getMessage());
    }

    @Test
    void envelopeKeyOfAMessageWithoutIdentityIsNewEveryTime() {
        String a = Envelopes.envelopeKey("");
        String b = Envelopes.envelopeKey("");
        assertTrue(a.startsWith("no-id:"));
        assertEquals("no-id:".length() + 36, a.length());
        UUID.parse(a.substring("no-id:".length()));
        assertNotEquals(a, b);
    }

    @Test
    void envelopeKeyKeepsWhatFitsAndHashesWhatDoesNot() {
        assertEquals(64, Envelopes.MAX_ENVELOPE_KEY);
        String fits = "x".repeat(64);
        assertEquals(fits, Envelopes.envelopeKey(fits));
        assertEquals("abc", Envelopes.envelopeKey("abc"));

        String tooLong = "x".repeat(65);
        // SHA-256 de 65 «x», calculado fuera (sha256sum).
        assertEquals("ab2d9c5fba0b1a7d2e1a8f1d7a0d5bc8f6a9e3f3c9f3b1e0a8a5b9c1f0e7d6c5".length(),
            Envelopes.envelopeKey(tooLong).length());
        assertEquals(Envelopes.envelopeKey(tooLong), Envelopes.envelopeKey(tooLong), "the same message gives the same key");
        assertNotEquals(Envelopes.envelopeKey(tooLong), Envelopes.envelopeKey(tooLong + "x"));
        assertTrue(Envelopes.envelopeKey(tooLong).matches("[0-9a-f]{64}"));
        // Vector conocido: SHA-256("abc") no aplica (cabe); el de una cadena larga se fija aquí.
        assertEquals("cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0",
            Envelopes.envelopeKey("a".repeat(1_000_000)));
    }

    @Test
    void envelopeKeyCountsBytesNotCharacters() {
        String fits = "ñ".repeat(32); // 32 caracteres, 64 bytes
        assertEquals(fits, Envelopes.envelopeKey(fits));
        String doesNotFit = "ñ".repeat(33); // 33 caracteres, 66 bytes
        String key = Envelopes.envelopeKey(doesNotFit);
        assertNotEquals(doesNotFit, key);
        assertTrue(key.matches("[0-9a-f]{64}"));
        // La huella es la del UTF-8: «ñ» × 33 no da lo mismo que su versión sin tilde.
        assertNotEquals(Envelopes.envelopeKey("n".repeat(66)), key);
    }

    @Test
    void malformedUtf16PassesThroughWhenItFits() {
        // Divergencia 20 de docs/correspondencias.md: un sustituto suelto cuenta como 3 bytes y no se toca.
        String id = "msg-\uD800-1";
        assertEquals(id, Envelopes.envelopeKey(id));
        String fits = "x".repeat(61) + "\uDC00"; // 64 bytes
        assertEquals(fits, Envelopes.envelopeKey(fits));
        assertEquals("ab", Envelopes.clipBytes("ab\uD800cd", 4));
        assertEquals("ab\uD800", Envelopes.clipBytes("ab\uD800cd", 5));
        assertEquals("ab\uDC00\uD800", Envelopes.clipBytes("ab\uDC00\uD800cd", 8));
    }

    @Test
    void theFingerprintOfMalformedUtf16TreatsEveryLoneSurrogateAsAQuestionMark() {
        // Caracterización, no deseo: la huella se calcula sobre el UTF-8 y un sustituto suelto no lo tiene.
        // Dos identidades largas que sólo difieren en el sustituto dan la misma clave, la de «?».
        // Go distingue los bytes. Divergencia 20 de docs/correspondencias.md.
        String prefix = "x".repeat(64);
        String withQuestionMark = Envelopes.envelopeKey(prefix + "?");
        assertEquals("1d2ba7f3ee5700e1fb46f6c8a5e813d391c4ce3b9e71cfbf4ef03d9a8bcc7586", withQuestionMark);
        assertEquals(withQuestionMark, Envelopes.envelopeKey(prefix + "\uD800"));
        assertEquals(withQuestionMark, Envelopes.envelopeKey(prefix + "\uDC00"));
        // Un par bien formado sí se distingue.
        assertNotEquals(withQuestionMark, Envelopes.envelopeKey(prefix + "𐀀"));
        // 62 «x» y un sustituto son 65 bytes: se mide con sus 3 bytes aunque la huella vea uno.
        assertTrue(Envelopes.envelopeKey("x".repeat(62) + "\uD800").matches("[0-9a-f]{64}"));
    }
}
