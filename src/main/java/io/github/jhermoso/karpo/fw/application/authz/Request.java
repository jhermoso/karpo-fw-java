package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Lo que trae una petición para autorizarla.
 *
 * @param credentials la credencial, tal cual llegó
 * @param requestedOrganizations las organizaciones a las que quiere limitarse, si lo dice
 * @param correlationId la correlación de la petición
 */
public record Request(String credentials, Optional<List<UUID>> requestedOrganizations, Optional<String> correlationId) {

    public Request {
        Objects.requireNonNull(credentials, "credentials");
        requestedOrganizations = requestedOrganizations.map(List::copyOf);
        Objects.requireNonNull(correlationId, "correlationId");
    }
}
