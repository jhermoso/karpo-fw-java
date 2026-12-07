package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;

/**
 * Clase base de los identificadores tipados que se almacenan como UUID. Sustituye a la incrustación
 * de Go ({@code type PartyID struct{ domain.UUID }}): la subclase es una línea y hereda la igualdad
 * por clase y valor, el texto canónico e {@code isZero}.
 */
public abstract class UuidIdentifier implements Identifier, UUIDBacked {

    private final UUID value;

    protected UuidIdentifier(UUID value) {
        this.value = Objects.requireNonNull(value, "value");
    }

    @Override
    public final UUID baseUuid() {
        return value;
    }

    @Override
    public final boolean isZero() {
        return value.isZero();
    }

    /** Iguales si son de la misma clase exacta y tienen el mismo valor. */
    @Override
    public final boolean equals(Object o) {
        return o != null && o.getClass() == getClass() && ((UuidIdentifier) o).value.equals(value);
    }

    @Override
    public final int hashCode() {
        return value.hashCode();
    }

    /** El texto canónico del UUID. */
    @Override
    public final String toString() {
        return value.toString();
    }
}
