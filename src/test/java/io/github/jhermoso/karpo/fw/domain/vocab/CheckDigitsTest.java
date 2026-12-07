package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.vocab.CheckDigits.Result;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CheckDigitsTest {

    @Test
    void checkDigits() {
        Map<String, List<String>> valid = Map.of(
            "ES_DNI_MOD23", List.of("12345678Z", "00000000T"),
            "ES_NIE_MOD23", List.of("X1234567L", "Y0000000Z"),
            "ES_CIF", List.of("B12345674", "A58818501"),
            "PT_NIF_MOD11", List.of("123456789", "501964843"),
            "IT_CF", List.of("RSSMRA85T10A562S"),
            "DE_IDNR", List.of("65929970489"),
            "NL_BSN_MOD11", List.of("111222333", "123456782"),
            "BE_NN_MOD97", List.of("85.07.30-033.28", "17073003384"),
            "EL_AFM_MOD11", List.of("090000045"),
            "HR_OIB_ISO7064", List.of("69435151530", "94577403194"));
        Map<String, List<String>> invalid = Map.of(
            "ES_DNI_MOD23", List.of("12345678A"),
            "PT_NIF_MOD11", List.of("123456780"),
            "IT_CF", List.of("RSSMRA85T10A562T"),
            "DE_IDNR", List.of("12345678903"), // cumple ISO 7064 pero no se repite ningún dígito
            "NL_BSN_MOD11", List.of("111222334"),
            "BE_NN_MOD97", List.of("85073003329"),
            "EL_AFM_MOD11", List.of("090000046"),
            "HR_OIB_ISO7064", List.of("69435151531"));
        valid.forEach((key, numbers) -> numbers.forEach(
            n -> assertEquals(Result.VALID, CheckDigits.check(key, n), key + " " + n + " should be valid")));
        invalid.forEach((key, numbers) -> numbers.forEach(
            n -> assertEquals(Result.INVALID, CheckDigits.check(key, n), key + " " + n + " should be invalid")));
        assertEquals(Result.UNKNOWN_KEY, CheckDigits.check("XX_UNKNOWN", "1"), "unknown algorithm");
        // FR: el control son los diez primeros dígitos módulo 511.
        String spi = "3023217600" + String.format(Locale.ROOT, "%03d", 3023217600L % 511);
        assertEquals(Result.VALID, CheckDigits.check("FR_SPI_MOD511", spi), "FR SPI");
    }

    @Test
    void keysAreTheThirteenAlgorithmsInOrder() {
        assertEquals(List.of("BE_NN_MOD97", "DE_IDNR", "EL_AFM_MOD11", "ES_CIF", "ES_DNI_MOD23", "ES_NIE_MOD23",
            "ES_NIF", "ES_NSS_MOD97", "FR_SPI_MOD511", "HR_OIB_ISO7064", "IT_CF", "NL_BSN_MOD11", "PT_NIF_MOD11"),
            List.copyOf(CheckDigits.keys()));
        assertThrows(UnsupportedOperationException.class, () -> CheckDigits.keys().add("X"));
        for (String key : CheckDigits.keys()) {
            assertEquals(Result.INVALID, CheckDigits.check(key, ""), key);
        }
    }

    @Test
    void spanishKeysNotCoveredByTheGoTest() {
        assertEquals(Result.VALID, CheckDigits.check("ES_NIF", "K1234567L"));
        assertEquals(Result.VALID, CheckDigits.check("ES_NIF", "12345678Z"));
        assertEquals(Result.VALID, CheckDigits.check("ES_NIF", "X1234567L"));
        assertEquals(Result.VALID, CheckDigits.check("ES_NIF", "Q2826000H"));
        assertEquals(Result.INVALID, CheckDigits.check("ES_NIF", "K1234567A"));
        assertEquals(Result.VALID, CheckDigits.check("ES_NSS_MOD97", "28 1234567 840"));
        assertEquals(Result.INVALID, CheckDigits.check("ES_NSS_MOD97", "281234567841"));
        // Con el número en 10^7 justo, el valor ya es la concatenación provincia‖número.
        assertEquals(Result.VALID, CheckDigits.check("ES_NSS_MOD97", "281000000016"));
        // P exige letra: el dígito equivalente no vale.
        assertEquals(Result.VALID, CheckDigits.check("ES_CIF", "P1234567D"));
        assertEquals(Result.INVALID, CheckDigits.check("ES_CIF", "P12345674"));
    }

    @Test
    void normalizeDocumentNumber() {
        assertEquals("12345678Z", CheckDigits.normalizeDocumentNumber(" 12.345.678/z "));
        assertEquals("ABCDEF", CheckDigits.normalizeDocumentNumber("a+b/c.d-e f"));
        assertEquals("", CheckDigits.normalizeDocumentNumber(" -./+ "));
        // Sólo se quitan esos cinco caracteres: ni la coma ni el guion bajo.
        assertEquals("A,B_C", CheckDigits.normalizeDocumentNumber("a,b_c"));
        // Con región turca «i».toUpperCase() daría «İ».
        assertEquals("IT", CheckDigits.normalizeDocumentNumber("it"));
        assertThrows(NullPointerException.class, () -> CheckDigits.normalizeDocumentNumber(null));
    }

    @Test
    void lengthsAreCountedInBytes() {
        // «ñ2345678Z» tiene 9 caracteres y 10 bytes: no es un DNI de 9.
        assertEquals(Result.INVALID, CheckDigits.check("ES_DNI_MOD23", "ñ2345678Z"));
        assertEquals("ab", Vocab.bytes("ab"));
        assertEquals("Ã±", Vocab.bytes("ñ"));
        assertEquals(4, Vocab.bytes("😀").length());
        assertEquals("aÂ\u0080", Vocab.bytes("a\u0080"), "U+0080 is the first two-byte character");
        assertEquals("\u007F", Vocab.bytes("\u007F"));
    }

    @Test
    void malformedUtf16NeverValidates() {
        // La vista por bytes cambia un sustituto suelto por «?», que ningún algoritmo da por bueno
        // (divergencia 20 de docs/correspondencias.md).
        assertEquals(Result.VALID, CheckDigits.check("ES_DNI_MOD23", "12345678Z"));
        for (String s : List.of("1234567\uD800Z", "12345678\uDC00", "\uD80012345678Z", "12345678Z\uDC00", "1234\uDC00\uD800678Z")) {
            assertEquals(Result.INVALID, CheckDigits.check("ES_DNI_MOD23", s), s);
        }
        for (String key : CheckDigits.keys()) {
            assertEquals(Result.INVALID, CheckDigits.check(key, "\uD800"), key);
            assertEquals(Result.INVALID, CheckDigits.check(key, "12345678\uDC00"), key);
        }
        assertEquals(Result.UNKNOWN_KEY, CheckDigits.check("ES_DNI_MOD23\uD800", "12345678Z"));
        assertEquals("?", Vocab.bytes("\uD800"), "a lone surrogate has no UTF-8");
        assertEquals("a?b", Vocab.bytes("a\uDC00b"));
    }
}
