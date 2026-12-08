package io.github.jhermoso.karpo.fw.application.authz;

import com.fasterxml.jackson.annotation.JsonValue;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;

/**
 * Un permiso: {@code {Subdominio}.{Recurso}.{Acción}}. El constructor no valida (un permiso mal
 * formado nunca se concede: {@link #wellFormed()}); {@link #parse} sí.
 *
 * @param value el código
 */
public record Permission(@JsonValue String value) {

    /** El permiso que los contiene todos. */
    public static final Permission WILDCARD = new Permission("*.*.*");

    public Permission {
        Objects.requireNonNull(value, "value");
    }

    public static Permission of(String subdomain, String resource, String action) {
        return new Permission(subdomain + "." + resource + "." + action);
    }

    /** Tres partes separadas por puntos, ninguna en blanco. */
    public boolean wellFormed() {
        String[] parts = value.split("[.]", -1);
        if (parts.length != 3) {
            return false;
        }
        for (String part : parts) {
            if (GoText.trimSpace(part).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * El permiso de ese código, para constantes del programa.
     *
     * @throws IllegalArgumentException si está mal formado
     */
    public static Permission parse(String code) {
        Permission p = new Permission(code);
        if (!p.wellFormed()) {
            throw new IllegalArgumentException("authz: malformed permission " + GoText.quote(code)
                    + ", expected {Subdomain}.{Resource}.{Action}");
        }
        return p;
    }

    @Override
    public String toString() {
        return value;
    }
}
