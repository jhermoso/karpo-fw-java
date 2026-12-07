/*
 * Este fichero contiene código derivado de la biblioteca estándar de Go 1.27.0, paquete net/url
 * (src/net/url/url.go y src/net/url/gen_encoding_table.go): Parse, parse (con viaRequest falso),
 * getScheme, stringContainsCTLByte, parseAuthority, validUserinfo, parseHost, validOptionalPort,
 * ishex, unhex, shouldEscape, unescape y escape (en los modos de ruta, host, zona, usuario y
 * contraseña, y fragmento), setPath, EscapedPath, validEncoded, setFragment, EscapedFragment,
 * Userinfo.String, URL.String y URL.IsAbs.
 *
 * Copyright 2009 The Go Authors.
 *
 * Es una traducción a Java modificada: los errores se reducen a «no es una URL», los dos puntos
 * de más en el host se tratan sólo como hace Go 1.27 por defecto (urlstrictcolons), y no se
 * portan los modos de componente de consulta ni de segmento de ruta. El código original se
 * distribuye bajo la licencia BSD de tres cláusulas, cuyo texto íntegro está en
 * THIRD-PARTY-NOTICES.md, en la raíz del repositorio.
 */
package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.Locale;
import java.util.Optional;

/**
 * El analizador de URL de Go ({@code net/url.Parse}) y su escritura ({@code URL.String}).
 *
 * <p>Go trabaja byte a byte sobre el UTF-8 de la cadena. Aquí los campos guardan la vista por bytes
 * ({@link Vocab#bytes}: cada {@code char} es un byte), de modo que longitudes, cortes y escapes son
 * los mismos; la entrada y las salidas de la clase son cadenas normales.
 */
final class GoUrl {

    /** Qué parte de la URL se escapa o se desescapa. */
    private enum Mode { PATH, HOST, ZONE, USER_PASSWORD, FRAGMENT }

    private static final String UPPER_HEX = "0123456789ABCDEF";

    private String scheme = "";
    private String opaque = "";
    private boolean hasUser;
    private String username = "";
    private String password = "";
    private boolean passwordSet;
    private String host = "";
    private String path = "";
    private String rawPath = "";
    private boolean omitHost;
    private boolean forceQuery;
    private String rawQuery = "";
    private String fragment = "";
    private String rawFragment = "";

    private GoUrl() {
    }

    /** El esquema, en minúsculas. */
    String scheme() {
        return scheme;
    }

    /** El host con su puerto, sin escapar. Un byte que no es UTF-8 sale como U+FFFD, como al recorrerlo en Go. */
    String host() {
        return Vocab.unbytes(host);
    }

    void setHost(String host) {
        this.host = Vocab.bytes(host);
    }

    /** Dice si la URL es absoluta: tiene esquema. */
    boolean isAbs() {
        return !scheme.isEmpty();
    }

    private static boolean ishex(char c) {
        return '0' <= c && c <= '9' || 'a' <= c && c <= 'f' || 'A' <= c && c <= 'F';
    }

    private static int unhex(char c) {
        return 9 * (c >> 6) + (c & 15);
    }

    /** Dice si el byte hay que escaparlo en esa parte de la URL (RFC 3986, con las excepciones de Go). */
    private static boolean shouldEscape(char c, Mode mode) {
        // §2.3: caracteres no reservados (alfanuméricos)
        if ('a' <= c && c <= 'z' || 'A' <= c && c <= 'Z' || '0' <= c && c <= '9') {
            return false;
        }

        if (mode == Mode.HOST || mode == Mode.ZONE) {
            // §3.2.2: el host admite los subdelimitadores, los dos puntos y los corchetes; Go
            // admite además «<», «>» y las comillas.
            switch (c) {
                case '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=', ':', '[', ']', '<', '>', '"':
                    return false;
                default:
            }
        }

        switch (c) {
            case '-', '_', '.', '~': // §2.3: no reservados (marcas)
                return false;

            case '$', '&', '+', ',', '/', ':', ';', '=', '?', '@': // §2.2: reservados
                switch (mode) {
                    case PATH: // §3.3
                        return c == '?';
                    case USER_PASSWORD: // §3.2.1
                        return c == '@' || c == '/' || c == '?' || c == ':';
                    case FRAGMENT: // §4.1
                        return false;
                    default:
                }
                break;
            default:
        }

        if (mode == Mode.FRAGMENT) {
            switch (c) {
                case '!', '(', ')', '*':
                    return false;
                default:
            }
        }

        // Todo lo demás se escapa.
        return true;
    }

    /** Deshace los %XX. Devuelve null si alguno está mal formado o no se admite en esa parte. */
    private static String unescape(String s, Mode mode) {
        // Se buscan los %, comprobando que están bien formados.
        boolean escaped = false;
        for (int i = 0; i < s.length(); ) {
            char c = s.charAt(i);
            if (c == '%') {
                escaped = true;
                if (i + 2 >= s.length() || !ishex(s.charAt(i + 1)) || !ishex(s.charAt(i + 2))) {
                    return null;
                }
                // En el host sólo se admite %25 entre los escapes de ASCII (RFC 6874) y, aparte,
                // los de bytes no ASCII.
                boolean is25 = s.charAt(i + 1) == '2' && s.charAt(i + 2) == '5';
                if (mode == Mode.HOST && unhex(s.charAt(i + 1)) < 8 && !is25) {
                    return null;
                }
                if (mode == Mode.ZONE) {
                    // En la zona se admite además %20 y lo que el host admite sin escapar.
                    char v = (char) ((unhex(s.charAt(i + 1)) << 4 | unhex(s.charAt(i + 2))) & 0xFF);
                    if (!is25 && v != ' ' && shouldEscape(v, Mode.HOST)) {
                        return null;
                    }
                }
                i += 3;
            } else {
                if ((mode == Mode.HOST || mode == Mode.ZONE) && c < 0x80 && shouldEscape(c, mode)) {
                    return null;
                }
                i++;
            }
        }

        if (!escaped) {
            return s;
        }

        StringBuilder t = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%') {
                t.append((char) ((unhex(s.charAt(i + 1)) << 4 | unhex(s.charAt(i + 2))) & 0xFF));
                i += 2;
            } else {
                t.append(c);
            }
        }
        return t.toString();
    }

    /** Escapa con %XX los bytes que esa parte de la URL no admite. */
    private static String escape(String s, Mode mode) {
        StringBuilder t = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (shouldEscape(c, mode)) {
                if (t == null) {
                    t = new StringBuilder().append(s, 0, i);
                }
                t.append('%').append(UPPER_HEX.charAt(c >> 4)).append(UPPER_HEX.charAt(c & 15));
            } else if (t != null) {
                t.append(c);
            }
        }
        return t == null ? s : t.toString();
    }

    private String userinfo() {
        String s = escape(username, Mode.USER_PASSWORD);
        if (passwordSet) {
            s += ":" + escape(password, Mode.USER_PASSWORD);
        }
        return s;
    }

    /**
     * Separa el esquema ([a-zA-Z][a-zA-Z0-9+.-]*) del resto. Devuelve {esquema, resto}, con el
     * esquema vacío si no lo hay, o null si la cadena empieza por dos puntos.
     */
    private static String[] getScheme(String rawUrl) {
        for (int i = 0; i < rawUrl.length(); i++) {
            char c = rawUrl.charAt(i);
            if ('a' <= c && c <= 'z' || 'A' <= c && c <= 'Z') {
                continue;
            }
            if ('0' <= c && c <= '9' || c == '+' || c == '-' || c == '.') {
                if (i == 0) {
                    return new String[] {"", rawUrl};
                }
                continue;
            }
            if (c == ':') {
                if (i == 0) {
                    return null; // falta el esquema
                }
                return new String[] {rawUrl.substring(0, i), rawUrl.substring(i + 1)};
            }
            // Carácter no válido: no hay esquema.
            return new String[] {"", rawUrl};
        }
        return new String[] {"", rawUrl};
    }

    /**
     * Analiza una URL, absoluta o relativa. Intenta analizar el host aunque no haya esquema, así
     * que las ambigüedades de una URL sin esquema son las de Go.
     */
    static Optional<GoUrl> parse(String rawUrl) {
        String raw = Vocab.bytes(rawUrl);
        // Se separa el fragmento.
        int hash = raw.indexOf('#');
        String u = hash < 0 ? raw : raw.substring(0, hash);
        String frag = hash < 0 ? "" : raw.substring(hash + 1);
        GoUrl url = new GoUrl();
        if (!url.parseNoFragment(u)) {
            return Optional.empty();
        }
        if (!frag.isEmpty() && !url.setFragment(frag)) {
            return Optional.empty();
        }
        return Optional.of(url);
    }

    /** Analiza una URL sin fragmento. Dice si es válida. */
    private boolean parseNoFragment(String rawUrl) {
        if (stringContainsCtlByte(rawUrl)) {
            return false;
        }

        if (rawUrl.equals("*")) {
            path = "*";
            return true;
        }

        // Se separa el esquema, si lo hay.
        String[] split = getScheme(rawUrl);
        if (split == null) {
            return false;
        }
        scheme = split[0].toLowerCase(Locale.ROOT);
        String rest = split[1];

        if (rest.endsWith("?") && rest.indexOf('?') == rest.length() - 1) {
            forceQuery = true;
            rest = rest.substring(0, rest.length() - 1);
        } else {
            int question = rest.indexOf('?');
            if (question >= 0) {
                rawQuery = rest.substring(question + 1);
                rest = rest.substring(0, question);
            }
        }

        if (!rest.startsWith("/")) {
            if (!scheme.isEmpty()) {
                // Con esquema y sin barra inicial, es opaca.
                opaque = rest;
                return true;
            }

            // RFC 3986 §3.3: una referencia relativa sin esquema no puede llevar dos puntos en
            // su primer segmento, porque se confundiría con un esquema.
            int slash = rest.indexOf('/');
            String segment = slash < 0 ? rest : rest.substring(0, slash);
            if (segment.contains(":")) {
                return false;
            }
        }

        if ((!scheme.isEmpty() || !rest.startsWith("///")) && rest.startsWith("//")) {
            String authority = rest.substring(2);
            rest = "";
            int i = authority.indexOf('/');
            if (i >= 0) {
                rest = authority.substring(i);
                authority = authority.substring(0, i);
            }
            if (!parseAuthority(authority)) {
                return false;
            }
        } else if (!scheme.isEmpty() && rest.startsWith("/")) {
            // Con esquema y una sola barra: la URL no tiene host.
            omitHost = true;
        }

        // RawPath sólo se guarda si no es la codificación por defecto de la ruta: «a%2fb» sí,
        // «a%20b» no.
        return setPath(rest);
    }

    private boolean parseAuthority(String authority) {
        int i = authority.lastIndexOf('@');
        String parsedHost = parseHost(scheme, i < 0 ? authority : authority.substring(i + 1));
        if (parsedHost == null) {
            return false;
        }
        host = parsedHost;
        if (i < 0) {
            return true;
        }
        String userinfo = authority.substring(0, i);
        if (!validUserinfo(userinfo)) {
            return false;
        }
        int colon = userinfo.indexOf(':');
        if (colon < 0) {
            String name = unescape(userinfo, Mode.USER_PASSWORD);
            if (name == null) {
                return false;
            }
            username = name;
        } else {
            String name = unescape(userinfo.substring(0, colon), Mode.USER_PASSWORD);
            String pass = unescape(userinfo.substring(colon + 1), Mode.USER_PASSWORD);
            if (name == null || pass == null) {
                return false;
            }
            username = name;
            password = pass;
            passwordSet = true;
        }
        hasUser = true;
        return true;
    }

    /** Analiza host como autoridad sin usuario: host o host:puerto. Devuelve null si no vale. */
    private static String parseHost(String scheme, String host) {
        int openBracketIdx = host.lastIndexOf('[');
        if (openBracketIdx > 0) {
            return null; // literal de IP mal puesto
        } else if (openBracketIdx == 0) {
            // Un literal de IP: una dirección de la versión 6 entre corchetes, con puerto o sin él.
            int closeBracketIdx = host.lastIndexOf(']');
            if (closeBracketIdx < 0) {
                return null; // falta «]»
            }

            String colonPort = host.substring(closeBracketIdx + 1);
            if (!validOptionalPort(colonPort)) {
                return null;
            }
            String unescapedColonPort = unescape(colonPort, Mode.HOST);
            if (unescapedColonPort == null) {
                return null;
            }

            String hostname = host.substring(openBracketIdx + 1, closeBracketIdx);
            String unescapedHostname;
            // RFC 6874: la zona de una IPv6 va tras %25 y puede llevar escapes de caracteres que
            // el host no admite; sólo se desescapan los que el host sí admite.
            int zoneIdx = hostname.indexOf("%25");
            if (zoneIdx >= 0) {
                String hostPart = unescape(hostname.substring(0, zoneIdx), Mode.HOST);
                String zonePart = unescape(hostname.substring(zoneIdx), Mode.ZONE);
                if (hostPart == null || zonePart == null) {
                    return null;
                }
                unescapedHostname = hostPart + zonePart;
            } else {
                unescapedHostname = unescape(hostname, Mode.HOST);
                if (unescapedHostname == null) {
                    return null;
                }
            }

            // Sólo una IPv6 va entre corchetes.
            Optional<GoNetip.Addr> addr = GoNetip.parseAddr(unescapedHostname);
            if (addr.isEmpty() || addr.get().is4()) {
                return null;
            }
            return "[" + unescapedHostname + "]" + unescapedColonPort;
        } else {
            int i = host.indexOf(':');
            if (i != -1) {
                int lastColon = host.lastIndexOf(':');
                if (lastColon != i && !scheme.equals("http") && !scheme.equals("https")) {
                    // Con más de un «:», el puerto es lo que sigue al último; en http y https se
                    // toma desde el primero, así que la URL se rechaza.
                    i = lastColon;
                }
                if (!validOptionalPort(host.substring(i))) {
                    return null;
                }
            }
        }

        return unescape(host, Mode.HOST);
    }

    /** Fija la ruta a partir de su forma escapada. Dice si es válida. */
    private boolean setPath(String p) {
        String unescaped = unescape(p, Mode.PATH);
        if (unescaped == null) {
            return false;
        }
        path = unescaped;
        rawPath = p.equals(escape(unescaped, Mode.PATH)) ? "" : p;
        return true;
    }

    /**
     * La forma escapada de la ruta: la que llegó, si es una codificación válida de la ruta; si no,
     * una que se calcula.
     */
    private String escapedPath() {
        if (!rawPath.isEmpty() && validEncoded(rawPath, Mode.PATH)) {
            String p = unescape(rawPath, Mode.PATH);
            if (p != null && p.equals(path)) {
                return rawPath;
            }
        }
        if (path.equals("*")) {
            return "*"; // no se escapa
        }
        return escape(path, Mode.PATH);
    }

    /** Dice si s es una ruta (o un fragmento) codificada de forma válida. */
    private static boolean validEncoded(String s, Mode mode) {
        for (int i = 0; i < s.length(); i++) {
            // RFC 3986, apéndice A: una ruta admite ":" y "@" y los subdelimitadores; shouldEscape
            // no los distingue porque no sabe si están o no codificados.
            switch (s.charAt(i)) {
                case '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=', ':', '@':
                    break; // vale
                case '[', ']':
                    break; // vale: no los especifica la RFC, pero se dejan
                case '%':
                    break; // vale: se supone codificación porcentual
                default:
                    if (shouldEscape(s.charAt(i), mode)) {
                        return false;
                    }
            }
        }
        return true;
    }

    /** Como setPath, para el fragmento. */
    private boolean setFragment(String f) {
        String frag = unescape(f, Mode.FRAGMENT);
        if (frag == null) {
            return false;
        }
        fragment = frag;
        rawFragment = f.equals(escape(frag, Mode.FRAGMENT)) ? "" : f;
        return true;
    }

    /** Como escapedPath, para el fragmento. */
    private String escapedFragment() {
        if (!rawFragment.isEmpty() && validEncoded(rawFragment, Mode.FRAGMENT)) {
            String f = unescape(rawFragment, Mode.FRAGMENT);
            if (f != null && f.equals(fragment)) {
                return rawFragment;
            }
        }
        return escape(fragment, Mode.FRAGMENT);
    }

    /** Dice si port es vacío o ":" seguido de dígitos. */
    private static boolean validOptionalPort(String port) {
        if (port.isEmpty()) {
            return true;
        }
        if (port.charAt(0) != ':') {
            return false;
        }
        for (int i = 1; i < port.length(); i++) {
            char b = port.charAt(i);
            if (b < '0' || b > '9') {
                return false;
            }
        }
        return true;
    }

    /**
     * Reconstruye la URL: esquema:opaco?consulta#fragmento o
     * esquema://usuario@host/ruta?consulta#fragmento.
     */
    String string() {
        StringBuilder buf = new StringBuilder();
        if (!scheme.isEmpty()) {
            buf.append(scheme).append(':');
        }
        if (!opaque.isEmpty()) {
            buf.append(opaque);
        } else {
            if (!scheme.isEmpty() || !host.isEmpty() || hasUser) {
                if (!(omitHost && host.isEmpty() && !hasUser)) {
                    if (!host.isEmpty() || !path.isEmpty() || hasUser) {
                        buf.append("//");
                    }
                    if (hasUser) {
                        buf.append(userinfo()).append('@');
                    }
                    if (!host.isEmpty()) {
                        buf.append(escape(host, Mode.HOST));
                    }
                }
            }
            String p = escapedPath();
            if (omitHost && host.isEmpty() && !hasUser && p.startsWith("//")) {
                // Sin host, una ruta que empieza por «//» se leería como host: se escapa la primera barra.
                buf.append("%2F");
                p = p.substring(1);
            }
            if (!p.isEmpty() && p.charAt(0) != '/' && !host.isEmpty()) {
                buf.append('/');
            }
            if (buf.isEmpty()) {
                // RFC 3986 §4.2: un primer segmento con dos puntos se confundiría con un esquema;
                // se le antepone «./».
                int slash = p.indexOf('/');
                String segment = slash < 0 ? p : p.substring(0, slash);
                if (segment.contains(":")) {
                    buf.append("./");
                }
            }
            buf.append(p);
        }
        if (forceQuery || !rawQuery.isEmpty()) {
            buf.append('?').append(rawQuery);
        }
        if (!fragment.isEmpty()) {
            buf.append('#').append(escapedFragment());
        }
        return Vocab.unbytes(buf.toString());
    }

    /**
     * Dice si s es un usuario y contraseña válidos de la RFC 3986 §3.2.1: no reservados,
     * codificación porcentual, subdelimitadores y dos puntos.
     */
    private static boolean validUserinfo(String s) {
        for (int i = 0; i < s.length(); i++) {
            char r = s.charAt(i);
            if ('A' <= r && r <= 'Z' || 'a' <= r && r <= 'z' || '0' <= r && r <= '9') {
                continue;
            }
            switch (r) {
                case '-', '.', '_', ':', '~', '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=', '%':
                    continue;
                case '@':
                    // No lo permite la RFC, pero hay quien lo usa.
                    continue;
                default:
                    return false;
            }
        }
        return true;
    }

    /** Dice si s tiene algún byte de control ASCII. */
    private static boolean stringContainsCtlByte(String s) {
        for (int i = 0; i < s.length(); i++) {
            char b = s.charAt(i);
            if (b < ' ' || b == 0x7f) {
                return true;
            }
        }
        return false;
    }
}
