package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class URLTest {

    private static final List<List<String>> ROWS = GoTable.rows("url-go.tsv");

    @Test
    void url() {
        URL u = URL.of("HTTPS://Example.com/Path?q=1");
        assertEquals("https://example.com/Path?q=1", u.toString());
        // Parsed().Host de Go es aquí host().
        assertEquals("example.com", u.host());
        for (String bad : List.of("", "ftp://x.com", "/relative", "https://")) {
            assertValidation(() -> URL.of(bad));
        }
    }

    @Test
    void everyRowOfTheGoTableGivesWhatGoGave() {
        assertTrue(ROWS.size() >= 100, "the table has " + ROWS.size() + " rows");
        for (List<String> row : ROWS) {
            String got = GoTable.outcome(() -> {
                URL u = URL.of(row.get(1));
                return u + "\n" + u.scheme() + "\n" + u.host();
            });
            assertEquals(row.get(2), got, () -> "url " + row.get(1));
        }
    }

    @Test
    void theOnlyErrorCode() {
        // El mensaje cita la entrada ya recortada.
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"ftp://x.com\"",
            () -> URL.of("  ftp://x.com "));
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"\"", () -> URL.of(" "));
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"//x.com/a\"",
            () -> URL.of("//x.com/a"));
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"http:///a\"",
            () -> URL.of("http:///a"));
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"http://x.com/%zz\"",
            () -> URL.of("http://x.com/%zz"));
        assertThrows(NullPointerException.class, () -> URL.of(null));
    }

    @Test
    void ipv6ZoneThatCannotBeReadBackIsRejected() {
        // Go las acepta y devuelve una URL cuyo Parsed() es nil: "http://[fe80::1%25%C3%B1]/" para la
        // primera (divergencia 19 de docs/correspondencias.md). Lo escrito no se vuelve a leer.
        for (String s : List.of("http://[fe80::1%25ñ]/", "http://[fe80::1%25Ñ]:80/x",
            "http://[fe80::1%25e😀n%410]/")) {
            assertInvalid("url", "format", "an absolute http(s) URL is required, got \"" + s + "\"",
                () -> URL.of(s));
        }
        // El mensaje cita la entrada recortada, no la URL escrita.
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"HTTP://[FE80::1%25ñ]/\"",
            () -> URL.of(" HTTP://[FE80::1%25ñ]/ "));
        // La zona ASCII sí se vuelve a leer, como en Go.
        URL zoned = URL.of("http://[fe80::1%25en0]/");
        assertEquals("http://[fe80::1%25en0]/", zoned.toString());
        assertEquals("[fe80::1%en0]", zoned.host());
    }

    @Test
    void accessors() {
        URL u = URL.of("http://User:Pass@EXAMPLE.com:8080/a b?q=a b#f g");
        assertEquals("http://User:Pass@example.com:8080/a%20b?q=a b#f%20g", u.toString());
        assertEquals("http", u.scheme());
        assertEquals("example.com:8080", u.host());
        assertEquals("https", URL.of("HTTPS://x.com").scheme());
        // El host no ASCII se escribe escapado y se ofrece sin escapar.
        URL idn = URL.of("http://Ñandú.com/");
        assertEquals("http://%C3%B1and%C3%BA.com/", idn.toString());
        assertEquals("ñandú.com", idn.host());
        // Con región turca «I».toLowerCase() daría «ı».
        assertEquals("izmir.com", URL.of("http://IZMIR.COM/").host());
    }

    @Test
    void toUri() {
        URL u = URL.of("https://example.com/a%20b?q=1");
        assertEquals(Optional.of(URI.create("https://example.com/a%20b?q=1")), u.toURI());
        // La consulta queda como llegó; con un espacio, java.net.URI no la sabe leer.
        assertEquals(Optional.empty(), URL.of("http://x.com/?q=a b").toURI());
    }

    @Test
    void equality() {
        URL a = URL.of("HTTP://Example.com/x");
        assertEquals(a, URL.of("http://example.com/x"));
        assertEquals(a.hashCode(), URL.of("http://example.com/x").hashCode());
        assertEquals("http://example.com/x".hashCode(), a.hashCode());
        assertNotEquals(a, URL.of("http://example.com/X"));
        assertNotEquals(a, "http://example.com/x");
        assertFalse(a.equals(null));
    }

    @Test
    void malformedUtf16IsRejectedInsteadOfBecomingAQuestionMark() {
        // Un sustituto suelto no tiene UTF-8; la vista por bytes lo cambiaría por «?», el delimitador de
        // la consulta: "http://good.com\uD800.evil.com/" tendría host "good.com". Divergencia 20.
        for (String s : List.of(
            "http://good.com\uD800.evil.com/", // host
            "http://x.com/a\uD800b", // ruta
            "http://x.com/a?q=\uDC00", // consulta
            "http://u\uD800@x.com/", // usuario
            "http://u:p\uDC00@x.com/", // contraseña
            "http://x.com/a#f\uD800", // fragmento
            "http://x.com:80\uD800/", // puerto
            "http\uD800://x.com/", // esquema
            "http://x.com/\uDC00\uD800", // par invertido
            "\uD800http://x.com/",
            "http://x.com/\uDBFF")) {
            assertInvalid("url", "format", "an absolute http(s) URL is required, got \"" + s + "\"",
                () -> URL.of(s));
        }
        // El mensaje cita la entrada recortada, con el carácter recibido.
        assertInvalid("url", "format", "an absolute http(s) URL is required, got \"http://x.com/\uD800\"",
            () -> URL.of("  http://x.com/\uD800 "));
        // Un par bien formado se acepta y sale escapado como en Go 1.27.0.
        URL u = URL.of("http://x.com/a😀b?q=😀#f😀");
        assertEquals("http://x.com/a%F0%9F%98%80b?q=😀#f%F0%9F%98%80", u.toString());
        assertEquals("x.com", u.host());
        URL host = URL.of("http://x😀.com/");
        assertEquals("http://x%F0%9F%98%80.com/", host.toString());
        assertEquals("x😀.com", host.host());
    }
}
