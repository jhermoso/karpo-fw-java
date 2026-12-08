package io.github.jhermoso.karpo.fw.json;

import io.github.jhermoso.karpo.fw.domain.LongIdentifier;

/** Identificador numérico con tipo, de prueba ({@code type InvoiceNo struct{ domain.LongID }}). */
public final class InvoiceNo extends LongIdentifier {

    public InvoiceNo(long value) {
        super(value);
    }
}
