package io.github.jhermoso.karpo.fw.json;

import java.util.List;
import java.util.Map;

/**
 * El árbol de un documento JSON, tal como lo usa el códec. Los números guardan su texto, para no
 * pasar nunca por {@code double}.
 */
sealed interface Node {

    /** Un objeto; el mapa conserva el orden de llegada. */
    record Obj(Map<String, Node> fields) implements Node {
    }

    /** Un array. */
    record Arr(List<Node> items) implements Node {
    }

    /** Una cadena. */
    record Str(String value) implements Node {
    }

    /** Un número, con el texto con el que vino o con el que se escribirá. */
    record Num(String text) implements Node {
    }

    /** Un booleano. */
    record Bool(boolean value) implements Node {
    }

    /** El valor {@code null}. */
    enum Null implements Node {
        INSTANCE
    }

    /** Cómo nombrar la clase de un nodo en un mensaje de error. */
    static String describe(Node node) {
        return switch (node) {
            case Obj _ -> "an object";
            case Arr _ -> "an array";
            case Str _ -> "a string";
            case Num _ -> "a number";
            case Bool _ -> "a boolean";
            case Null _ -> "null";
        };
    }
}
