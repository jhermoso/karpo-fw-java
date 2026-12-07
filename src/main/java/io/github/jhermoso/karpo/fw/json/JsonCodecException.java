package io.github.jhermoso.karpo.fw.json;

/**
 * El códec JSON no ha podido escribir o leer un valor: el tipo no tiene forma JSON, el documento
 * no es JSON o no tiene la forma del tipo, o el constructor del tipo ha rechazado su contenido. La
 * causa es la excepción de Jackson, la del constructor del tipo, o ninguna.
 */
public final class JsonCodecException extends RuntimeException {

    /** Crea la excepción sin causa. */
    public JsonCodecException(String message) {
        super(message);
    }

    /** Crea la excepción con su causa. */
    public JsonCodecException(String message, Throwable cause) {
        super(message, cause);
    }
}
