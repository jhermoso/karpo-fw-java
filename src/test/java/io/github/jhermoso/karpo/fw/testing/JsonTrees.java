package io.github.jhermoso.karpo.fw.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Compara documentos JSON por árbol, con el modelo de árbol de Jackson (independiente del códec que
 * se prueba): el orden de las claves y los espacios no cuentan.
 */
public final class JsonTrees {

    private static final JsonMapper MAPPER = JsonMapper.shared();

    private JsonTrees() {
    }

    /** Afirma que los dos textos son el mismo documento. */
    public static void assertSameTree(String expected, String actual) {
        JsonNode e = MAPPER.readTree(expected);
        JsonNode a = MAPPER.readTree(actual);
        assertEquals(e, a, () -> "expected " + expected + " but was " + actual);
    }

    /** El texto del valor de la clave {@code key} de un documento que es un objeto. */
    public static String at(String document, String key) {
        JsonNode node = MAPPER.readTree(document).get(key);
        if (node == null) {
            throw new IllegalArgumentException("no key " + key);
        }
        return node.toString();
    }
}
