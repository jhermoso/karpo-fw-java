package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;

/** Identifica una solicitud de aprobación. */
public final class RequestID extends UuidIdentifier {

    /** Crea la identidad a partir de su valor. */
    public RequestID(UUID value) {
        super(value);
    }

    /** Devuelve una identidad nueva ({@code NewRequestID} de Go). */
    public static RequestID generate() {
        return new RequestID(UUID.generate());
    }
}
