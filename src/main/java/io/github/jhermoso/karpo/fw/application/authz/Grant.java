package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Objects;

/**
 * Una concesión de acceso sobre una organización.
 *
 * @param organizationId la organización
 * @param level el nivel de acceso
 * @param includeSubsidiaries si alcanza a sus filiales
 */
public record Grant(UUID organizationId, AccessLevel level, boolean includeSubsidiaries) {

    public Grant {
        Objects.requireNonNull(organizationId, "organizationId");
        Objects.requireNonNull(level, "level");
    }
}
