package io.github.jhermoso.karpo.fw.domain;

/** Identificador respaldado por un entero de 64 bits, para claves numéricas de secuencia o naturales. */
public record LongID(long value) implements Identifier, LongBacked {

    @Override
    public boolean isZero() {
        return value == 0;
    }

    @Override
    public long baseLong() {
        return value;
    }

    /** La representación decimal. */
    @Override
    public String toString() {
        return Long.toString(value);
    }
}
