/*
 * Este fichero contiene código derivado de la biblioteca estándar de Go 1.27.0, paquete net/mail
 * (src/net/mail/message.go): la parte de ParseAddress, parseSingleAddress y parseAddress que
 * reconoce un addr-spec sin nombre, consumeAddrSpec, consumeAtom, consumeDomainLiteral, consume,
 * skipSpace, isAtext, isDtext, isVchar e isMultibyte.
 *
 * Copyright 2009 The Go Authors.
 *
 * Es una traducción a Java modificada: sólo se porta el camino que puede devolver la misma cadena
 * que recibió, y los errores se reducen a «no es una dirección». La comprobación «invalid utf-8 in
 * address» de consumeAtom está adaptada: Go mira que los bytes del átomo sean UTF-8 válido; aquí
 * se mira, una vez y antes de analizar, que la cadena entera sea UTF-16 bien formado (sin
 * sustitutos sueltos), que es la forma que ese mismo defecto toma en un String de Java. El código
 * original se distribuye
 * bajo la licencia BSD de tres cláusulas, cuyo texto íntegro está en THIRD-PARTY-NOTICES.md, en
 * la raíz del repositorio.
 */
package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Optional;

/**
 * El analizador de direcciones de correo de Go ({@code net/mail.ParseAddress}), reducido a lo que
 * {@link Email} le pregunta: la dirección sin nombre que hay en la cadena.
 *
 * <p>{@code Email} sólo acepta una cadena si Go devuelve esa misma cadena como dirección y sin
 * nombre. Eso deja fuera, sin tener que analizarlos, tres caminos de Go cuya dirección es siempre
 * más corta que la entrada: la parte local entre comillas (la dirección sale sin ellas), la forma
 * {@code nombre <dirección>} o de grupo, y los comentarios entre paréntesis detrás de la dirección.
 * Aquí los tres dan «no hay dirección».
 */
final class MailAddrSpec {

    private final String all;
    private int pos;

    private MailAddrSpec(String s) {
        this.all = s;
    }

    /** La dirección (parte local, '@' y dominio) si la cadena entera es un addr-spec. */
    static Optional<String> parseAddress(String address) {
        // El equivalente de «invalid utf-8 in address» de consumeAtom: un sustituto suelto no se
        // puede escribir en UTF-8, así que la cadena no es una dirección. A partir de aquí,
        // isMultibyte sólo ve caracteres bien formados.
        if (!GoText.isWellFormed(address)) {
            return Optional.empty();
        }
        MailAddrSpec p = new MailAddrSpec(address);
        p.skipSpace();
        if (p.empty()) {
            return Optional.empty(); // no hay dirección
        }
        Optional<String> spec = p.consumeAddrSpec();
        if (spec.isEmpty()) {
            return Optional.empty(); // Go probaría «nombre <dirección>»: nunca es la entrada
        }
        p.skipSpace();
        if (!p.empty()) {
            return Optional.empty(); // sobra algo: un comentario (nunca es la entrada) u otra cosa
        }
        return spec;
    }

    private Optional<String> consumeAddrSpec() {
        // local-part = dot-atom / quoted-string
        skipSpace();
        if (empty()) {
            return Optional.empty();
        }
        if (peek() == '"') {
            return Optional.empty(); // entre comillas: Go la devuelve sin ellas, nunca es la entrada
        }
        Optional<String> localPart = consumeAtom();
        if (localPart.isEmpty()) {
            return Optional.empty();
        }

        if (!consume('@')) {
            return Optional.empty(); // falta la arroba
        }

        // domain = dot-atom / domain-literal
        skipSpace();
        if (empty()) {
            return Optional.empty(); // falta el dominio
        }
        Optional<String> domain = peek() == '[' ? consumeDomainLiteral() : consumeAtom();
        if (domain.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(localPart.get() + "@" + domain.get());
    }

    /** Un dot-atom: caracteres atext y puntos, sin punto inicial, final ni doble. */
    private Optional<String> consumeAtom() {
        int i = pos;
        while (i < all.length() && isAtext(all.charAt(i))) {
            i++;
        }
        if (i == pos) {
            return Optional.empty();
        }
        String atom = all.substring(pos, i);
        pos = i;
        if (atom.startsWith(".") || atom.contains("..") || atom.endsWith(".")) {
            return Optional.empty();
        }
        return Optional.of(atom);
    }

    /** Un literal de dominio: entre corchetes, caracteres dtext que además forman una dirección IP. */
    private Optional<String> consumeDomainLiteral() {
        // Se salta el «[» inicial.
        if (!consume('[')) {
            return Optional.empty();
        }

        // El dtext.
        int start = pos;
        while (true) {
            if (empty()) {
                return Optional.empty(); // sin cerrar
            }
            if (peek() == ']') {
                break;
            }
            if (!isDtext(peek())) {
                return Optional.empty();
            }
            pos++;
        }
        String dtext = all.substring(start, pos);

        // Se salta el «]» final.
        consume(']');

        // El literal tiene que ser una dirección IP.
        if (dtext.startsWith("IPv6:")) {
            if (parseIp(dtext.substring("IPv6:".length())).isEmpty()) {
                return Optional.empty();
            }
        } else if (!parseIp(dtext).filter(a -> a.is4() || a.is4In6()).isPresent()) {
            return Optional.empty();
        }
        return Optional.of("[" + dtext + "]");
    }

    /** {@code net.ParseIP}: una dirección de {@code netip.ParseAddr} sin zona. */
    private static Optional<GoNetip.Addr> parseIp(String s) {
        return GoNetip.parseAddr(s).filter(a -> a.zone().isEmpty());
    }

    private boolean consume(char c) {
        if (empty() || peek() != c) {
            return false;
        }
        pos++;
        return true;
    }

    /** Se salta los espacios y los tabuladores iniciales. */
    private void skipSpace() {
        while (pos < all.length() && (all.charAt(pos) == ' ' || all.charAt(pos) == '\t')) {
            pos++;
        }
    }

    private char peek() {
        return all.charAt(pos);
    }

    private boolean empty() {
        return pos >= all.length();
    }

    /** Dice si es un carácter atext de la RFC 5322 o un punto (aquí siempre se lee un dot-atom). */
    private static boolean isAtext(char r) {
        switch (r) {
            // RFC 5322 3.2.3: especiales
            case '(', ')', '<', '>', '[', ']', ':', ';', '@', '\\', ',', '"':
                return false;
            default:
                return isVchar(r);
        }
    }

    /** Dice si es un carácter visible (VCHAR) de la RFC 5322. */
    private static boolean isVchar(char r) {
        return '!' <= r && r <= '~' || isMultibyte(r);
    }

    /** Dice si es un carácter de varios bytes en UTF-8, como admite la RFC 6532. */
    private static boolean isMultibyte(char r) {
        return r >= 0x80;
    }

    /** Dice si es un carácter dtext de la RFC 5322: visible, salvo «[», «]» y «\». */
    private static boolean isDtext(char r) {
        if (r == '[' || r == ']' || r == '\\') {
            return false;
        }
        return isVchar(r);
    }
}
