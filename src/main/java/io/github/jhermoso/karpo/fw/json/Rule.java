package io.github.jhermoso.karpo.fw.json;

/** La regla de un tipo: cómo se escribe y cómo se lee. Las reglas son inmutables. */
abstract class Rule {

    /** Escribe un valor no nulo del tipo. */
    abstract Node write(Object value);

    /** Lee un valor del tipo de un nodo (que puede ser el nodo {@code null}). */
    abstract Object read(Node node);

    /** ¿Es {@code node} el valor cero de Go de este tipo, que dentro de un opcional se lee como ausente? */
    boolean readsAsAbsent(Node node) {
        return false;
    }

    /** El valor de una propiedad cuya clave no viene. Por omisión, la propiedad es obligatoria. */
    Object absent() {
        throw new JsonCodecException("required property is missing");
    }

    /** ¿Se omite la clave de una propiedad con este valor? Por omisión, nunca. */
    boolean omitted(Object value) {
        return false;
    }

    /** ¿Es {@code value} el valor vacío del tipo (lo que {@code omitempty} de Go no escribe)? */
    boolean isEmpty(Object value) {
        return false;
    }

    /** El valor vacío del tipo, para una clave con {@code omitempty} que no viene. */
    Object empty() {
        throw new JsonCodecException("required property is missing");
    }

    /** Lanza el error de «el documento no tiene la forma del tipo». */
    static JsonCodecException mismatch(String expected, Node got) {
        return new JsonCodecException("expected " + expected + " but found " + Node.describe(got));
    }
}
