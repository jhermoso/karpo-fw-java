package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Quién dice ser el que llama, tal como lo dejó la autenticación. No valida nada: {@link #complete()}
 * dice si tiene lo necesario para resolver su autorización.
 *
 * @param subject el sujeto
 * @param name su nombre
 * @param partyId la party que es, si lo es
 * @param kind qué clase de actor
 * @param claims lo demás que traía la credencial
 */
public record Principal(UUID subject, String name, Optional<UUID> partyId, ActorKind kind, Map<String, String> claims) {

    public Principal {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(partyId, "partyId");
        Objects.requireNonNull(kind, "kind");
        claims = Map.copyOf(claims);
    }

    /** Tiene sujeto y nombre, y además party salvo que sea un servicio. */
    public boolean complete() {
        if (subject.isZero() || GoText.trimSpace(name).isEmpty()) {
            return false;
        }
        return kind == ActorKind.SERVICE || partyId.filter(id -> !id.isZero()).isPresent();
    }
}
