package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LanguageCodeTest {

    @Test
    void languageCode() {
        assertEquals("es", LanguageCode.of("es").value());
        assertEquals("ca", LanguageCode.of(" CA ").toString());
        assertEquals(LanguageCode.of("en"), new LanguageCode("EN"));
        // Con región turca «I».toLowerCase() daría «ı»; aquí no.
        assertEquals("it", LanguageCode.of("IT").value());
        assertInvalid("language", "iso639", "unknown ISO 639-1 language \"xx\"", () -> LanguageCode.of("xx"));
        assertInvalid("language", "iso639", "unknown ISO 639-1 language \" SPA \"", () -> LanguageCode.of(" SPA "));
        assertInvalid("language", "iso639", "unknown ISO 639-1 language \"\"", () -> LanguageCode.of(""));
        assertThrows(NullPointerException.class, () -> LanguageCode.of(null));
    }
}
