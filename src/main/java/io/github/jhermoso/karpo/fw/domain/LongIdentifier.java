package io.github.jhermoso.karpo.fw.domain;

/**
 * Clase base de los identificadores tipados que se almacenan como entero de 64 bits. Sustituye a la
 * incrustación de Go ({@code type InvoiceNo struct{ domain.LongID }}).
 */
public abstract class LongIdentifier implements Identifier, LongBacked {

    private final long value;

    protected LongIdentifier(long value) {
        this.value = value;
    }

    @Override
    public final long baseLong() {
        return value;
    }

    @Override
    public final boolean isZero() {
        return value == 0;
    }

    /** Iguales si son de la misma clase exacta y tienen el mismo valor. */
    @Override
    public final boolean equals(Object o) {
        return o != null && o.getClass() == getClass() && ((LongIdentifier) o).value == value;
    }

    @Override
    public final int hashCode() {
        return Long.hashCode(value);
    }

    /** La representación decimal. */
    @Override
    public final String toString() {
        return Long.toString(value);
    }
}
