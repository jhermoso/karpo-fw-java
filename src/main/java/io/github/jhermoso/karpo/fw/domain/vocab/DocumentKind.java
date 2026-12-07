package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.Objects;

/**
 * El tipo de un documento de identificación. El conjunto es abierto: además de las constantes, un
 * contexto puede definir los suyos.
 */
public record DocumentKind(String value) {

    /** DNI. */
    public static final DocumentKind NATIONAL_ID = new DocumentKind("national_id");
    /** NIE. */
    public static final DocumentKind RESIDENT_CARD = new DocumentKind("resident_card");
    /** NIF / CIF: acepta cualquier forma de NIF español (DNI, NIE, CIF, NIF K/L/M). */
    public static final DocumentKind TAX_ID = new DocumentKind("tax_id");
    /** Pasaporte. */
    public static final DocumentKind PASSPORT = new DocumentKind("passport");
    /** NSS. */
    public static final DocumentKind SOCIAL_SECURITY = new DocumentKind("social_security");
    public static final DocumentKind OTHER = new DocumentKind("other");

    public DocumentKind {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value;
    }
}
