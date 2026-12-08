package io.github.jhermoso.karpo.fw.application.authorization;

import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Directory;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.application.authz.Principal;
import io.github.jhermoso.karpo.fw.application.authz.Request;
import io.github.jhermoso.karpo.fw.application.authz.Resolution;
import io.github.jhermoso.karpo.fw.application.authz.Resolver;
import io.github.jhermoso.karpo.fw.application.authz.ServicePrincipal;
import io.github.jhermoso.karpo.fw.application.authz.Subject;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * El resolvedor que consulta un {@link Directory} (el {@code authorization.Resolver} de Go).
 *
 * <p><strong>Concurrencia:</strong> inmutable; tan seguro entre hilos como su directorio.
 */
public final class DirectoryResolver implements Resolver {

    private static final String DEFAULT_TENANT = "erp-security";

    /**
     * Las opciones del resolvedor.
     *
     * @param tenantId el inquilino que llevan los contextos; vacío es {@code erp-security}
     * @param servicePrincipals los servicios que pueden llamar, con sus permisos
     */
    public record Options(String tenantId, List<ServicePrincipal> servicePrincipals) {

        /** El inquilino por defecto y ningún servicio. */
        public static final Options DEFAULTS = new Options(DEFAULT_TENANT, List.of());

        public Options {
            tenantId = tenantId.isEmpty() ? DEFAULT_TENANT : tenantId;
            servicePrincipals = List.copyOf(servicePrincipals);
        }
    }

    private final Directory directory;
    private final Options options;

    public DirectoryResolver(Directory directory, Options options) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override
    public Resolution resolve(Context ctx, Principal p, Request request) {
        if (!p.complete()) {
            return Resolution.denied(Resolution.REASON_INCOMPLETE_PRINCIPAL);
        }
        if (p.kind() == ActorKind.SERVICE) {
            return service(p, request); // un servicio no está en el directorio
        }
        Optional<Subject> found;
        try {
            found = directory.subject(ctx, p.subject());
        } catch (RuntimeException e) {
            return Resolution.undetermined("repository-failure");
        }
        if (found.isEmpty()) {
            return Resolution.denied(Resolution.REASON_UNKNOWN_SUBJECT);
        }
        Subject s = found.get();
        if (!s.active()) {
            return Resolution.denied(Resolution.REASON_INACTIVE_USER);
        }
        if (s.locked()) {
            return Resolution.denied(Resolution.REASON_LOCKED_USER);
        }
        // Go devuelve "invalid-snapshot" si el contexto no valida; aquí no puede pasar, porque el
        // principal completo ya garantiza sujeto, nombre y party, y las organizaciones efectivas
        // salen de las concesiones (divergencia 51).
        AuthorizationContext.Builder b = AuthorizationContext
                .builder(options.tenantId(), p.subject(), p.name(), ActorKind.HUMAN)
                .globalAdmin(s.permissions().contains(Permission.WILDCARD))
                .grants(s.grants())
                .permissions(s.permissions())
                .requestedOrganizations(request.requestedOrganizations().orElse(List.of()))
                .policyVersion(Authz.policyVersion(s.active(), s.roles(), s.permissions(), s.grants()));
        p.partyId().ifPresent(b::actorPartyId);
        request.correlationId().ifPresent(b::correlationId);
        return Resolution.allowed(b.build());
    }

    private Resolution service(Principal p, Request request) {
        for (ServicePrincipal sp : options.servicePrincipals()) {
            if (!sp.subject().equals(p.subject())) {
                continue;
            }
            ServicePrincipal named = sp.name().isEmpty() ? new ServicePrincipal(sp.subject(), p.name(), sp.permissions()) : sp;
            try {
                return Resolution.allowed(Authz.servicePrincipalContext(options.tenantId(), named, request));
            } catch (ValidationException e) {
                return Resolution.undetermined("invalid-service-principal");
            }
        }
        return Resolution.denied(Resolution.REASON_UNKNOWN_SERVICE);
    }
}
