package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Identificador único universal de la RFC 9562. {@link #NIL} es el UUID nulo.
 *
 * <p>No es {@link java.util.UUID}: aquél no genera la versión 7, acepta {@code 1-2-3-4-5} y rechaza
 * la forma de 32 hexadecimales y la forma entre llaves.
 */
public record UUID(long mostSigBits, long leastSigBits) implements Identifier, UUIDBacked {

    /** El UUID nulo (el valor cero de Go). */
    public static final UUID NIL = new UUID(0, 0);

    private static final Sequencer SEQUENCER = new Sequencer();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    /**
     * Devuelve un UUID nuevo ordenado por tiempo (versión 7), que mantiene compactos los índices
     * B-tree. Los UUID generados por un proceso son estrictamente crecientes: dentro del mismo
     * milisegundo se usa un contador de 12 bits (RFC 9562, método 1), así que ordenar por id
     * conserva el orden de creación.
     */
    public static UUID generate() {
        long high = SEQUENCER.next(System.currentTimeMillis());
        byte[] random = new byte[8];
        RANDOM.nextBytes(random);
        return new UUID(high, withVariant(ByteBuffer.wrap(random).getLong()));
    }

    /** Pone la variante de la RFC 9562 en los dos bits altos. */
    static long withVariant(long random) {
        return (random & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
    }

    /**
     * El reloj y el contador de la versión 7. Cada llamada devuelve la mitad alta del UUID
     * (milisegundos, versión y contador), siempre mayor que la anterior.
     */
    static final class Sequencer {

        private long lastMillis;
        private int sequence;

        synchronized long next(long nowMillis) {
            long ms = nowMillis;
            if (ms <= lastMillis) {
                ms = lastMillis;
                sequence++;
                if (sequence > 0x0FFF) {
                    ms++;
                    sequence = 0;
                }
            } else {
                sequence = 0;
            }
            lastMillis = ms;
            return (ms << 16) | 0x7000L | sequence;
        }
    }

    /**
     * Analiza la forma canónica de 36 caracteres, la hexadecimal de 32 o cualquiera de las dos
     * entre llaves. Admite mayúsculas.
     *
     * @throws InvalidIdentityException si la cadena no es un UUID
     */
    public static UUID parse(String s) {
        String t = s;
        if (t.startsWith("{")) {
            t = t.substring(1);
        }
        if (t.endsWith("}")) {
            t = t.substring(0, t.length() - 1);
        }
        // Un sustituto suelto no tiene UTF-8: getBytes lo cambiaría por «?» y el mensaje citaría un
        // carácter que nadie envió. Se rechaza antes, citando lo recibido sin las llaves.
        if (!GoText.isWellFormed(t)) {
            throw malformed(t);
        }
        // Go mide y corta en bytes de UTF-8, y sólo después mira si son hexadecimales: el mensaje cita
        // la cadena en el punto en que falla, también cuando lleva algo que no es ASCII.
        byte[] b = t.getBytes(StandardCharsets.UTF_8);
        if (b.length == 36) {
            if (b[8] != '-' || b[13] != '-' || b[18] != '-' || b[23] != '-') {
                throw malformed(t);
            }
            byte[] hex = new byte[32];
            System.arraycopy(b, 0, hex, 0, 8);
            System.arraycopy(b, 9, hex, 8, 4);
            System.arraycopy(b, 14, hex, 12, 4);
            System.arraycopy(b, 19, hex, 16, 4);
            System.arraycopy(b, 24, hex, 20, 12);
            t = new String(hex, StandardCharsets.UTF_8);
        } else if (b.length != 32) {
            throw malformed(t);
        }
        // Un hexadecimal es ASCII: si todos lo son, la cadena mide 32 caracteres.
        for (int i = 0; i < t.length(); i++) {
            if (!HexFormat.isHexDigit(t.charAt(i))) {
                throw malformed(t);
            }
        }
        return new UUID(HexFormat.fromHexDigitsToLong(t, 0, 16), HexFormat.fromHexDigitsToLong(t, 16, 32));
    }

    private static InvalidIdentityException malformed(String s) {
        return new InvalidIdentityException("malformed uuid " + GoText.quote(s));
    }

    /**
     * Construye un UUID a partir de su representación de 16 bytes (la de la RFC, big-endian).
     *
     * @throws InvalidIdentityException si no son 16 bytes
     */
    public static UUID fromBytes(byte[] b) {
        if (b.length != 16) {
            throw new InvalidIdentityException("uuid requires 16 bytes, got " + b.length);
        }
        ByteBuffer buf = ByteBuffer.wrap(b);
        return new UUID(buf.getLong(), buf.getLong());
    }

    @Override
    public boolean isZero() {
        return mostSigBits == 0 && leastSigBits == 0;
    }

    @Override
    public UUID baseUuid() {
        return this;
    }

    /** La representación de 16 bytes, big-endian. Cada llamada devuelve un array nuevo. */
    public byte[] bytes() {
        return ByteBuffer.allocate(16).putLong(mostSigBits).putLong(leastSigBits).array();
    }

    /** La representación canónica 8-4-4-4-12 en minúsculas. */
    @Override
    public String toString() {
        String hex = HEX.toHexDigits(mostSigBits) + HEX.toHexDigits(leastSigBits);
        return hex.substring(0, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12, 16) + "-"
            + hex.substring(16, 20) + "-" + hex.substring(20);
    }
}
