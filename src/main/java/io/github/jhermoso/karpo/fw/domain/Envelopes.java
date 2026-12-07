package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** La identidad con la que se guarda un mensaje recibido. */
public final class Envelopes {

    /** Cuántos bytes caben en la identidad guardada de un mensaje. */
    public static final int MAX_ENVELOPE_KEY = 64;

    private Envelopes() {
    }

    /**
     * Recorta {@code s} a {@code n} bytes de UTF-8 como mucho, sin partir un punto de código.
     *
     * @throws IllegalArgumentException si {@code n} es negativo
     */
    public static String clipBytes(String s, int n) {
        if (n < 0) {
            throw new IllegalArgumentException("n must not be negative: " + n);
        }
        int bytes = 0;
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            bytes += GoText.utf8Length(cp);
            if (bytes > n) {
                return s.substring(0, i);
            }
            i += Character.charCount(cp);
        }
        return s;
    }

    /**
     * La identidad con la que se guarda un mensaje recibido: la suya, o su huella SHA-256 en
     * hexadecimal (64 caracteres) cuando no cabe en {@link #MAX_ENVELOPE_KEY} bytes. Un mismo
     * mensaje enviado otra vez da la misma huella: así se reconoce lo que ya está guardado. Un
     * mensaje sin identidad no se puede reconocer: recibe una identidad nueva cada vez, que no
     * coincide con la de ningún otro.
     */
    public static String envelopeKey(String id) {
        if (id.isEmpty()) {
            return "no-id:" + UUID.generate();
        }
        if (GoText.utf8Length(id) <= MAX_ENVELOPE_KEY) {
            return id;
        }
        return HexFormat.of().formatHex(sha256().digest(id.getBytes(StandardCharsets.UTF_8)));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // Todo JDK está obligado a traer SHA-256.
            throw new IllegalStateException(e);
        }
    }
}
