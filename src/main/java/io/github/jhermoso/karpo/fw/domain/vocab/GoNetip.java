/*
 * Este fichero contiene código derivado de la biblioteca estándar de Go 1.27.0, paquete net/netip
 * (src/net/netip/netip.go): ParseAddr, parseIPv4Fields, parseIPv4 y parseIPv6, más la
 * comprobación de Addr.Is4In6.
 *
 * Copyright 2009 The Go Authors.
 *
 * Es una traducción a Java modificada: no se porta el tipo Addr ni su aritmética, y los errores
 * se reducen a «no válida». El código original se distribuye bajo la licencia BSD de tres
 * cláusulas, cuyo texto íntegro está en THIRD-PARTY-NOTICES.md, en la raíz del repositorio.
 */
package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.Optional;

/** El analizador de direcciones IP de Go ({@code netip.ParseAddr}), que comparten el correo y la URL. */
final class GoNetip {

    /**
     * Lo que hace falta saber de una dirección analizada.
     *
     * @param is4 es una IPv4 escrita con puntos
     * @param is4In6 es una IPv6 que representa una IPv4 (::ffff:a.b.c.d)
     * @param zone la zona tras '%', o vacía
     */
    record Addr(boolean is4, boolean is4In6, String zone) {
    }

    private GoNetip() {
    }

    /** Analiza una dirección IPv4 con puntos o una IPv6, con zona o sin ella. */
    static Optional<Addr> parseAddr(String s) {
        for (int i = 0; i < s.length(); i++) {
            switch (s.charAt(i)) {
                case '.':
                    return parseIPv4(s);
                case ':':
                    return parseIPv6(s);
                case '%':
                    return Optional.empty(); // falta la dirección IPv6
                default:
            }
        }
        return Optional.empty();
    }

    /**
     * Analiza in[off:end] como cuatro campos decimales y los deja en fields a partir de at. Cada
     * campo vale como mucho 255 y no lleva ceros a la izquierda.
     */
    private static boolean parseIPv4Fields(String in, int off, int end, int[] fields, int at) {
        int val = 0;
        int pos = 0;
        int digLen = 0; // número de dígitos del octeto en curso
        String s = in.substring(off, end);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                if (digLen == 1 && val == 0) {
                    return false; // octeto con cero a la izquierda
                }
                val = val * 10 + c - '0';
                digLen++;
                if (val > 255) {
                    return false;
                }
            } else if (c == '.') {
                if (i == 0 || i == s.length() - 1 || s.charAt(i - 1) == '.') {
                    return false; // cada campo necesita al menos un dígito
                }
                if (pos == 3) {
                    return false; // demasiado larga
                }
                fields[at + pos] = val;
                pos++;
                val = 0;
                digLen = 0;
            } else {
                return false; // carácter inesperado
            }
        }
        if (pos < 3) {
            return false; // demasiado corta
        }
        fields[at + 3] = val;
        return true;
    }

    private static Optional<Addr> parseIPv4(String s) {
        int[] fields = new int[4];
        if (!parseIPv4Fields(s, 0, s.length(), fields, 0)) {
            return Optional.empty();
        }
        return Optional.of(new Addr(true, false, ""));
    }

    private static Optional<Addr> parseIPv6(String in) {
        String s = in;

        // Se separa la zona, si la hay.
        String zone = "";
        int i = s.indexOf('%');
        if (i != -1) {
            zone = s.substring(i + 1);
            s = s.substring(0, i);
            if (zone.isEmpty()) {
                return Optional.empty(); // «%» sin zona
            }
        }

        int[] ip = new int[16];
        int ellipsis = -1; // posición de la elipsis en ip

        // Una elipsis inicial sólo puede ser de dos caracteres.
        if (s.length() >= 2 && s.charAt(0) == ':' && s.charAt(1) == ':') {
            ellipsis = 0;
            s = s.substring(2);
            if (s.isEmpty()) {
                return Optional.of(new Addr(false, false, zone)); // «::»
            }
        }

        // Bucle que analiza los grupos hexadecimales.
        i = 0;
        while (i < 16) {
            int off = 0;
            int acc = 0;
            for (; off < s.length(); off++) {
                char c = s.charAt(off);
                if (c >= '0' && c <= '9') {
                    acc = (acc << 4) + (c - '0');
                } else if (c >= 'a' && c <= 'f') {
                    acc = (acc << 4) + (c - 'a' + 10);
                } else if (c >= 'A' && c <= 'F') {
                    acc = (acc << 4) + (c - 'A' + 10);
                } else {
                    break;
                }
                if (off > 3) {
                    return Optional.empty(); // más de cuatro dígitos en un grupo
                }
            }
            if (off == 0) {
                return Optional.empty(); // un grupo sin dígitos
            }

            // Si lo que sigue es un punto, el resto es una IPv4 incrustada.
            if (off < s.length() && s.charAt(off) == '.') {
                if (ellipsis < 0 && i != 12) {
                    return Optional.empty(); // la IPv4 sólo puede sustituir a los dos últimos grupos
                }
                if (i + 4 > 16) {
                    return Optional.empty(); // no cabe
                }
                int end = in.length();
                if (!zone.isEmpty()) {
                    end -= zone.length() + 1;
                }
                if (!parseIPv4Fields(in, end - s.length(), end, ip, i)) {
                    return Optional.empty();
                }
                s = "";
                i += 4;
                break;
            }

            // Se guarda el grupo de 16 bits.
            ip[i] = acc >> 8;
            ip[i + 1] = acc & 0xFF;
            i += 2;

            // ¿Se acabó la cadena?
            s = s.substring(off);
            if (s.isEmpty()) {
                break;
            }

            // Si no, tiene que seguir un «:» y algo más.
            if (s.charAt(0) != ':' || s.length() == 1) {
                return Optional.empty();
            }
            s = s.substring(1);

            // ¿Elipsis?
            if (s.charAt(0) == ':') {
                if (ellipsis >= 0) {
                    return Optional.empty(); // ya había una
                }
                ellipsis = i;
                s = s.substring(1);
                if (s.isEmpty()) { // puede ir al final
                    break;
                }
            }
        }

        // Tiene que haberse consumido toda la cadena.
        if (!s.isEmpty()) {
            return Optional.empty();
        }

        // Si la dirección no está completa, la elipsis se expande.
        if (i < 16) {
            if (ellipsis < 0) {
                return Optional.empty(); // demasiado corta
            }
            int n = 16 - i;
            for (int j = i - 1; j >= ellipsis; j--) {
                ip[j + n] = ip[j];
            }
            for (int j = ellipsis; j < ellipsis + n; j++) {
                ip[j] = 0;
            }
        } else if (ellipsis >= 0) {
            return Optional.empty(); // la elipsis tiene que valer al menos por un grupo de ceros
        }
        return Optional.of(new Addr(false, is4In6(ip), zone));
    }

    /** Dice si los 80 primeros bits son cero y los 16 siguientes, uno. */
    private static boolean is4In6(int[] ip) {
        for (int j = 0; j < 10; j++) {
            if (ip[j] != 0) {
                return false;
            }
        }
        return ip[10] == 0xFF && ip[11] == 0xFF;
    }
}
