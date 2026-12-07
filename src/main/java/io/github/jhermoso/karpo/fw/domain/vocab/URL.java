package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;

/**
 * Una URL http(s) absoluta (sitios web, documentos, callbacks). El esquema y el host se guardan
 * en minúsculas; la ruta, con los escapes que hagan falta; la consulta, tal como llegó.
 */
public final class URL {

    private final String value;
    private final String scheme;
    private final String host;

    private URL(String value, String scheme, String host) {
        this.value = value;
        this.scheme = scheme;
        this.host = host;
    }

    /** Valida una URL http o https absoluta con host. */
    public static URL of(String s) {
        String t = GoText.trimSpace(s);
        // Un sustituto suelto no se puede escribir en UTF-8: la vista por bytes lo cambiaría por «?»,
        // que es el delimitador de la consulta. Lo que no se puede escribir y volver a leer no es una URL.
        if (!GoText.isWellFormed(t)) {
            throw rejected(t);
        }
        GoUrl u = GoUrl.parse(t).filter(URL::isAbsoluteHttp).orElseThrow(() -> rejected(t));
        u.setHost(GoText.toLower(u.host()));
        String value = u.string();
        // El host que se ofrece es el de la URL ya escrita, como si se volviera a analizar. Si lo
        // escrito no se puede volver a leer (una zona IPv6 con algo que no es ASCII), no es una URL.
        GoUrl again = GoUrl.parse(value).orElseThrow(() -> rejected(t));
        return new URL(value, again.scheme(), again.host());
    }

    private static boolean isAbsoluteHttp(GoUrl u) {
        return u.isAbs() && !u.host().isEmpty() && (u.scheme().equals("http") || u.scheme().equals("https"));
    }

    private static ValidationException rejected(String t) {
        return Vocab.invalid("url", "format", "an absolute http(s) URL is required, got " + Vocab.quote(t));
    }

    /** El esquema: "http" o "https". */
    public String scheme() {
        return scheme;
    }

    /** El host, con el puerto si lo hay ("example.com:8080"), sin escapar. */
    public String host() {
        return host;
    }

    /** La URL como {@link URI}, o vacío si el JDK no la sabe leer. */
    public Optional<URI> toURI() {
        try {
            return Optional.of(new URI(value));
        } catch (URISyntaxException _) {
            return Optional.empty();
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof URL other && value.equals(other.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    /** La URL. */
    @Override
    public String toString() {
        return value;
    }
}
