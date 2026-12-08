package io.github.jhermoso.karpo.fw.json;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;

/** Identificador con tipo sobre UUID, de prueba ({@code type PartyID struct{ domain.UUID }}). */
public final class PartyId extends UuidIdentifier {

    public PartyId(UUID value) {
        super(value);
    }
}
