package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class RawJsonTest {

    @Test
    void keepsTheTextAsGiven() {
        RawJson raw = RawJson.of("{ \"a\" : \"é\" }");
        assertEquals("{ \"a\" : \"é\" }", raw.text());
        assertArrayEquals("{ \"a\" : \"é\" }".getBytes(StandardCharsets.UTF_8), raw.utf8());
    }

    @Test
    void doesNotValidateTheSyntaxWhenBuilt() {
        RawJson broken = RawJson.of("{");
        assertFalse(broken.isValid());
        assertTrue(RawJson.of("{}").isValid());
        assertTrue(new RawJson("null").isValid());
    }

    @Test
    void equalityIsByText() {
        assertEquals(RawJson.of("{}"), new RawJson("{}"));
        assertEquals(RawJson.of("{}").hashCode(), new RawJson("{}").hashCode());
        assertNotEquals(RawJson.of("{}"), RawJson.of("{ }"));
    }

    @Test
    void nullAndEmptyAreRejected() {
        assertThrows(NullPointerException.class, () -> RawJson.of(null));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> RawJson.of(""));
        assertEquals("raw JSON must not be empty", e.getMessage());
    }
}
