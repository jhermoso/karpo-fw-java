package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.internal.GoText;

/**
 * Quien hace una operación (auditoría, autorización): una party (persona, organización o cuenta de
 * servicio) o el propio sistema.
 */
public final class Actor {

    /** El actor de las operaciones que no lanza una party (trabajos, migraciones, relays). */
    public static final Actor SYSTEM = new Actor(UUID.NIL, "System");

    private final UUID partyId;
    private final String name;

    private Actor(UUID partyId, String name) {
        this.partyId = partyId;
        this.name = name;
    }

    /** Crea un actor para una party. El nombre se recorta. */
    public static Actor of(UUID partyId, String name) {
        String trimmed = GoText.trimSpace(name);
        Validation v = new Validation();
        v.require(partyId != null && !partyId.isZero(), "partyId", "required", "party id is required");
        v.require(!trimmed.isEmpty(), "name", "required", "actor name is required");
        v.throwIfInvalid();
        return new Actor(partyId, trimmed);
    }

    /** La party; {@link UUID#NIL} si es el sistema. */
    public UUID partyId() {
        return partyId;
    }

    public String name() {
        return name;
    }

    /** Dice si el actor es el sistema. */
    public boolean isSystem() {
        return partyId.isZero();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Actor other && partyId.equals(other.partyId) && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return 31 * partyId.hashCode() + name.hashCode();
    }

    /** Devuelve "Name (id)" o, si es el sistema, sólo el nombre. */
    @Override
    public String toString() {
        if (isSystem()) {
            return name;
        }
        return name + " (" + partyId + ")";
    }
}
