package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.internal.GoJson;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Un documento JSON ya escrito, que se transporta sin interpretar: lo que en Go es {@code
 * json.RawMessage}. Sustituye a {@code []byte} cuando los bytes llevan JSON.
 *
 * <p>No valida la sintaxis al construir (se pregunta con {@link #isValid()}); sólo rechaza {@code
 * null} y el texto vacío, porque «sin carga» se dice con {@code Optional.empty()}. La igualdad es
 * por texto.
 *
 * @param text el texto del documento
 */
public record RawJson(String text) {

    /** Valida que hay texto. */
    public RawJson {
        Objects.requireNonNull(text, "text");
        if (text.isEmpty()) {
            throw new IllegalArgumentException("raw JSON must not be empty");
        }
    }

    /** Crea el valor a partir de su texto. */
    public static RawJson of(String text) {
        return new RawJson(text);
    }

    /** ¿Es el texto un documento JSON bien formado ({@code json.Valid} de Go)? */
    public boolean isValid() {
        return GoJson.isValid(text);
    }

    /** El texto en UTF-8. */
    public byte[] utf8() {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
