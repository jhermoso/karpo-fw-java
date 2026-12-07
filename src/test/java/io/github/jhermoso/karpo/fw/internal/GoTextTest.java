package io.github.jhermoso.karpo.fw.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Los resultados esperados son los de Go 1.27.0; si una fila falla, se corrige GoText, no la fila. */
class GoTextTest {

    @ParameterizedTest
    @ValueSource(ints = {0x0009, 0x000A, 0x000B, 0x000C, 0x000D, 0x0020, 0x0085, 0x00A0, 0x1680, 0x2000,
        0x2007, 0x200A, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000})
    void isSpaceAcceptsGoSpaces(int cp) {
        assertTrue(GoText.isSpace(cp));
    }

    @ParameterizedTest
    @ValueSource(ints = {0x0008, 0x000E, 0x001C, 0x001D, 0x001E, 0x001F, 0x0021, 0x1FFF, 0x200B, 0x180E, 0x0041})
    void isSpaceRejectsWhatGoRejects(int cp) {
        assertFalse(GoText.isSpace(cp));
    }

    @Test
    void trimSpace() {
        assertEquals("x", GoText.trimSpace("\u00A0 x \u0085"));
        assertEquals("\u001Cx", GoText.trimSpace("\u001Cx"));
        assertEquals("", GoText.trimSpace(" \t\u3000"));
        assertEquals("", GoText.trimSpace(""));
        assertEquals("a b", GoText.trimSpace("a b"));
    }

    @Test
    void fieldsAndCollapseSpaces() {
        assertEquals("a b", GoText.collapseSpaces(" a \u00A0\t b "));
        assertEquals(List.of("a", "b"), GoText.fields(" a \u00A0\t b "));
        assertEquals(List.of("ab", "c"), GoText.fields("ab c"));
        assertEquals(List.of(), GoText.fields("  "));
        assertEquals(List.of(), GoText.fields(""));
        assertEquals(List.of("x"), GoText.fields("x"));
    }

    @Test
    void toUpperAndToLowerWorkCodePointByCodePoint() {
        assertEquals("\u00DF", GoText.toUpper("\u00DF"));
        assertEquals("I", GoText.toUpper("i"));
        assertEquals("ABC1", GoText.toUpper("abc1"));
        assertEquals("i", GoText.toLower("\u0130"));
        assertEquals("i", GoText.toLower("I"));
        // ΟΔΟΣ: la sigma final queda como σ, no como ς.
        assertEquals("\u03BF\u03B4\u03BF\u03C3", GoText.toLower("\u039F\u0394\u039F\u03A3"));
        // Un carácter suplementario (DESERET) cambia de caja como punto de código.
        assertEquals("\uD801\uDC28", GoText.toLower("\uD801\uDC00"));
        assertEquals("\uD801\uDC00", GoText.toUpper("\uD801\uDC28"));
    }

    @ParameterizedTest
    @CsvSource({
        "\u212A, k",
        "SO-2026-001, so-2026-001",
        "\u03F4, \u03D1",
        "\u017F, s",
        "\u017F, S",
        "\u00B5, \u03BC",
        "\u03C2, \u03C3",
        "\u1E9E, \u00DF",
        "\u01C5, \u01C6",
        "\u01C5, \u01C4",
        "\u0130, \u0130",
        "\u0131, \u0131",
        "\u0390, \u1FD3",
        "\u1FD3, \u0390",
        "\u03B0, \u1FE3",
        "\u1FE3, \u03B0",
        "\uFB05, \uFB06",
        "\uFB06, \uFB05",
        "abc, abc",
        "\uD801\uDC00x, \uD801\uDC28X",
    })
    void equalFoldTrue(String a, String b) {
        assertTrue(GoText.equalFold(a, b));
        assertTrue(GoText.equalFold(b, a));
    }

    @ParameterizedTest
    @CsvSource({
        "\u0130, i",
        "\u0131, I",
        "\u0130, I",
        "\u0131, i",
        "\u0130, \u0131",
        "\u00DF, ss",
        "a, b",
        "ab, a",
        "a, ab",
        "\u0390, \u1FE3",
        "\uFB05, \u03B0",
    })
    void equalFoldFalse(String a, String b) {
        assertFalse(GoText.equalFold(a, b));
        assertFalse(GoText.equalFold(b, a));
    }

    @Test
    void equalFoldOfEmptyStrings() {
        assertTrue(GoText.equalFold("", ""));
        assertFalse(GoText.equalFold("", "a"));
        assertFalse(GoText.equalFold("a", ""));
    }

    @Test
    void runeCountAndUtf8Length() {
        assertEquals(1, GoText.runeCount("\u00F1"));
        assertEquals(2, GoText.utf8Length("\u00F1"));
        assertEquals(1, GoText.runeCount("\u20AC"));
        assertEquals(3, GoText.utf8Length("\u20AC"));
        assertEquals(1, GoText.runeCount("\uD83D\uDE00"));
        assertEquals(4, GoText.utf8Length("\uD83D\uDE00"));
        assertEquals(0, GoText.utf8Length(""));
        assertEquals(10, GoText.utf8Length("a\u00F1\u20AC\uD83D\uDE00"));
        // Bordes exactos de cada tramo de UTF-8.
        assertEquals(1, GoText.utf8Length(0x7F));
        assertEquals(2, GoText.utf8Length(0x80));
        assertEquals(2, GoText.utf8Length(0x7FF));
        assertEquals(3, GoText.utf8Length(0x800));
        assertEquals(3, GoText.utf8Length(0xFFFF));
        assertEquals(4, GoText.utf8Length(0x10000));
    }

    @Test
    void compareCodePointsIsNotStringCompareTo() {
        String fullwidthTilde = "\uFF5E";
        String emoji = "\uD83D\uDE00";
        assertTrue(GoText.compareCodePoints(fullwidthTilde, emoji) < 0);
        assertTrue(GoText.compareCodePoints(emoji, fullwidthTilde) > 0);
        // La diferencia que se fija: String.compareTo ordena por UTF-16 y da lo contrario.
        assertTrue(fullwidthTilde.compareTo(emoji) > 0);

        assertEquals(0, GoText.compareCodePoints("abc", "abc"));
        assertEquals(0, GoText.compareCodePoints("", ""));
        assertEquals(-1, GoText.compareCodePoints("a", "b"));
        assertEquals(1, GoText.compareCodePoints("b", "a"));
        assertTrue(GoText.compareCodePoints("a", "ab") < 0);
        assertTrue(GoText.compareCodePoints("ab", "a") > 0);
        assertTrue(GoText.compareCodePoints("", "a") < 0);
        assertTrue(GoText.compareCodePoints("x" + emoji + "a", "x" + emoji + "b") < 0);
    }

    @Test
    void quote() {
        assertEquals("\"a\\\"b\\n\u00F1\\x00\"", GoText.quote("a\"b\n\u00F1\u0000"));
        assertEquals("\"\\\\\\a\\b\\f\\r\\t\\v\"", GoText.quote("\\\u0007\b\f\r\t\u000B"));
        assertEquals("\"\\x1f\\x7f \u0080~\"", GoText.quote("\u001F\u007F \u0080~"));
        assertEquals("\"\\x1b\"", GoText.quote("\u001B"));
        assertEquals("\"\"", GoText.quote(""));
    }

    @Test
    void isControlAndContainsControl() {
        assertTrue(GoText.isControl(0x0085));
        assertTrue(GoText.isControl(0x0000));
        assertTrue(GoText.isControl(0x007F));
        assertFalse(GoText.isControl('a'));
        assertTrue(GoText.containsControl("a\u0000b"));
        assertFalse(GoText.containsControl("ab"));
        assertFalse(GoText.containsControl(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\uD800", "\uD800a", "\uD800", "\uDC00a", "a\uDC00", "\uDC00\uD800", "a\uD800𐀀",
        "😀\uDE00", "\uDBFF", "\uDFFF"})
    void isWellFormedRejectsLoneSurrogates(String s) {
        assertFalse(GoText.isWellFormed(s));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "퟿", "", "😀", "a😀b", "𐀀", "􏿿",
        "�", "ñ€"})
    void isWellFormedAcceptsEverythingThatHasUtf8(String s) {
        assertTrue(GoText.isWellFormed(s));
    }

    @Test
    void aLoneSurrogateCountsAsOneCodePointAndThreeBytes() {
        // Divergencia 20 de docs/correspondencias.md: el texto libre lo deja pasar y las medidas lo cuentan así.
        assertEquals(2, GoText.runeCount("a\uD800"));
        assertEquals(4, GoText.utf8Length("a\uD800"));
        assertEquals(3, GoText.utf8Length(0xDC00));
    }
}
