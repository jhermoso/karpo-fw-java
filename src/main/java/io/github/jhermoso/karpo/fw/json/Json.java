package io.github.jhermoso.karpo.fw.json;

import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * El códec JSON del framework: escribe y lee los valores con <strong>la forma que tienen en
 * karpo-fw-go</strong> (docs/correspondencias.md, §1.4). Jackson analiza y escribe el texto; qué
 * forma tiene cada tipo lo deciden las reglas del códec, nunca un valor por defecto de Jackson. Un
 * tipo sin regla no tiene forma JSON y lanza {@link JsonCodecException}, al escribir y al leer.
 *
 * <p>«El mismo documento que Go» es igualdad de árbol, no de bytes: las claves se escriben en
 * orden alfabético y una lista vacía es siempre {@code []}.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos. No tiene estado mutable salvo la caché de
 * veredictos de forma por clase, que es un {@code ClassValue}.
 */
public final class Json {

    private Json() {
    }

    /**
     * Escribe {@code value} como JSON.
     *
     * @throws JsonCodecException si el tipo (o el de alguno de sus valores) no tiene forma JSON
     */
    public static RawJson encode(Object value) {
        Objects.requireNonNull(value, "value");
        return RawJson.of(Tree.write(Shapes.writeDynamic(value), true));
    }

    /**
     * Lee un valor de tipo {@code type} de un documento JSON.
     *
     * @throws JsonCodecException si el tipo no tiene forma JSON, el documento no es JSON, no tiene
     *     la forma del tipo o el tipo rechaza su contenido
     */
    public static <T> T decode(RawJson json, Class<T> type) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(type, "type");
        Rule rule = Shapes.ruleFor(type);
        Object value = rule.read(Tree.parse(json.text()));
        @SuppressWarnings("unchecked") // la regla de un Class<T> devuelve un T (o su envoltorio)
        T typed = (T) value;
        return typed;
    }

    /**
     * Lee una página de elementos de tipo {@code item} ({@code Page<T>} no se puede pedir con un
     * {@code Class}).
     *
     * @throws JsonCodecException como {@link #decode}
     */
    public static <T> Page<T> decodePage(RawJson json, Class<T> item) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(item, "item");
        Object value = Domain.page(Shapes.ruleFor(item)).read(Tree.parse(json.text()));
        @SuppressWarnings("unchecked") // la regla de página con la regla de T devuelve un Page<T>
        Page<T> typed = (Page<T>) value;
        return typed;
    }

    /**
     * La huella de {@code value}: el SHA-256, en hexadecimal, del texto de {@link #encode}. Sólo es
     * estable dentro de Java (depende del orden alfabético de las claves).
     *
     * @throws JsonCodecException como {@link #encode}
     */
    public static String fingerprint(Object value) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(encode(value).text().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }

    /**
     * Comprueba que {@code type} tiene forma JSON, para fallar al componer y no al ejecutar.
     *
     * @throws JsonCodecException si no la tiene; el mensaje nombra el tipo rechazado y el camino
     */
    public static void requireShape(Class<?> type) {
        Objects.requireNonNull(type, "type");
        Shapes.ruleFor(type);
    }
}
