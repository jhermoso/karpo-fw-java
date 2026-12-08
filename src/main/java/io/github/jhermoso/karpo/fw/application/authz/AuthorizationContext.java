package io.github.jhermoso.karpo.fw.application.authz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * El contexto de autorización de una petición (el {@code authz.Context} de Go): quién es el sujeto,
 * qué tiene concedido y sobre qué organizaciones actúa. Inmutable y siempre válido: sólo se
 * construye con {@link #builder}, que aplica las invariantes, también al leerlo de JSON.
 *
 * <p>Los accesores se llaman como las claves del contrato en el cable.
 */
public final class AuthorizationContext {

    private final String tenantId;
    private final UUID subjectId;
    private final String subjectName;
    private final ActorKind actorKind;
    private final Optional<UUID> actorPartyId;
    private final boolean globalAdmin;
    private final List<Grant> grants;
    private final List<Permission> permissions;
    private final List<UUID> requestedOrganizationIds;
    private final List<UUID> effectiveOrganizationIds;
    private final String policyVersion;
    private final Optional<String> correlationId;

    private AuthorizationContext(Builder b, List<UUID> effective) {
        this.tenantId = b.tenantId;
        this.subjectId = b.subjectId;
        this.subjectName = b.subjectName;
        this.actorKind = b.actorKind;
        this.actorPartyId = b.actorPartyId;
        this.globalAdmin = b.globalAdmin;
        this.grants = b.grants;
        this.permissions = b.permissions;
        this.requestedOrganizationIds = b.requested;
        this.effectiveOrganizationIds = effective;
        this.policyVersion = b.policyVersion;
        this.correlationId = b.correlationId;
    }

    /** Empieza un contexto con lo que siempre hace falta. */
    public static Builder builder(String tenantId, UUID subjectId, String subjectName, ActorKind actorKind) {
        return new Builder(tenantId, subjectId, subjectName, actorKind);
    }

    @JsonCreator
    private static AuthorizationContext fromJson(
            @JsonProperty("tenantId") String tenantId,
            @JsonProperty("subjectId") UUID subjectId,
            @JsonProperty("subjectName") String subjectName,
            @JsonProperty("actorKind") ActorKind actorKind,
            @JsonProperty("actorPartyId") Optional<UUID> actorPartyId,
            @JsonProperty("isGlobalAdmin") boolean globalAdmin,
            @JsonProperty("grants") List<Grant> grants,
            @JsonProperty("permissions") List<Permission> permissions,
            @JsonProperty("requestedOrganizationIds") List<UUID> requested,
            @JsonProperty("effectiveOrganizationIds") List<UUID> effective,
            @JsonProperty("policyVersion") String policyVersion,
            @JsonProperty("correlationId") Optional<String> correlationId) {
        Builder b = builder(tenantId, subjectId, subjectName, actorKind).globalAdmin(globalAdmin).grants(grants)
                .permissions(permissions).requestedOrganizations(requested).effectiveOrganizations(effective)
                .policyVersion(policyVersion);
        actorPartyId.ifPresent(b::actorPartyId);
        correlationId.ifPresent(b::correlationId);
        return b.build();
    }

    /**
     * Las organizaciones sobre las que se actúa: las concedidas, sin repetir y en su orden,
     * limitadas a las pedidas si se pidió alguna.
     */
    public static List<UUID> effectiveOrganizations(List<Grant> grants, List<UUID> requested) {
        List<UUID> out = new ArrayList<>();
        for (Grant g : grants) {
            UUID id = g.organizationId();
            if (!out.contains(id) && (requested.isEmpty() || requested.contains(id))) {
                out.add(id);
            }
        }
        return List.copyOf(out);
    }

    /** Monta un {@link AuthorizationContext}. No es seguro entre hilos. */
    public static final class Builder {

        private final String tenantId;
        private final UUID subjectId;
        private final String subjectName;
        private final ActorKind actorKind;
        private Optional<UUID> actorPartyId = Optional.empty();
        private boolean globalAdmin;
        private List<Grant> grants = List.of();
        private List<Permission> permissions = List.of();
        private List<UUID> requested = List.of();
        private Optional<List<UUID>> effective = Optional.empty();
        private String policyVersion = "";
        private Optional<String> correlationId = Optional.empty();

        private Builder(String tenantId, UUID subjectId, String subjectName, ActorKind actorKind) {
            this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
            this.subjectId = Objects.requireNonNull(subjectId, "subjectId");
            this.subjectName = Objects.requireNonNull(subjectName, "subjectName");
            this.actorKind = Objects.requireNonNull(actorKind, "actorKind");
        }

        /** La party que actúa; el id cero cuenta como no dicho. */
        public Builder actorPartyId(UUID partyId) {
            this.actorPartyId = Optional.of(partyId).filter(id -> !id.isZero());
            return this;
        }

        public Builder globalAdmin(boolean globalAdmin) {
            this.globalAdmin = globalAdmin;
            return this;
        }

        public Builder grants(List<Grant> grants) {
            this.grants = List.copyOf(grants);
            return this;
        }

        public Builder permissions(List<Permission> permissions) {
            this.permissions = List.copyOf(permissions);
            return this;
        }

        public Builder requestedOrganizations(List<UUID> requested) {
            this.requested = List.copyOf(requested);
            return this;
        }

        /** Las organizaciones efectivas; si no se dicen, se calculan con {@link #effectiveOrganizations}. */
        public Builder effectiveOrganizations(List<UUID> effective) {
            this.effective = Optional.of(List.copyOf(effective));
            return this;
        }

        public Builder policyVersion(String policyVersion) {
            this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion");
            return this;
        }

        /** La correlación; vacía cuenta como no dicha. */
        public Builder correlationId(String correlationId) {
            this.correlationId = Optional.of(correlationId).filter(id -> !id.isEmpty());
            return this;
        }

        /**
         * @throws ValidationException si falta el sujeto o su nombre, si un actor humano no tiene
         *     party, o si alguna organización efectiva no está entre las concedidas
         */
        public AuthorizationContext build() {
            if (subjectId.isZero() || GoText.trimSpace(subjectName).isEmpty()) {
                throw new ValidationException("subject and name are required");
            }
            if (actorKind == ActorKind.HUMAN && actorPartyId.isEmpty()) {
                throw new ValidationException("a human actor requires a party id (contract v1, invariant 5)");
            }
            List<UUID> granted = grants.stream().map(Grant::organizationId).toList();
            List<UUID> effectiveIds = effective.orElseGet(() -> AuthorizationContext.effectiveOrganizations(grants, requested));
            if (!granted.containsAll(effectiveIds)) {
                throw new ValidationException(
                        "effective organizations must be a subset of the grants (contract v1, invariant 2)");
            }
            return new AuthorizationContext(this, effectiveIds);
        }
    }

    public String tenantId() {
        return tenantId;
    }

    public UUID subjectId() {
        return subjectId;
    }

    public String subjectName() {
        return subjectName;
    }

    public ActorKind actorKind() {
        return actorKind;
    }

    public Optional<UUID> actorPartyId() {
        return actorPartyId;
    }

    public boolean isGlobalAdmin() {
        return globalAdmin;
    }

    public List<Grant> grants() {
        return grants;
    }

    public List<Permission> permissions() {
        return permissions;
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public List<UUID> requestedOrganizationIds() {
        return requestedOrganizationIds;
    }

    public List<UUID> effectiveOrganizationIds() {
        return effectiveOrganizationIds;
    }

    public String policyVersion() {
        return policyVersion;
    }

    public Optional<String> correlationId() {
        return correlationId;
    }

    /** Quién actúa: la party si la hay y, si no, el sujeto, con el nombre del sujeto. */
    public Actor actor() {
        return Actor.of(actorPartyId.orElse(subjectId), subjectName);
    }

    /** Un permiso mal formado nunca se tiene; el administrador global y el comodín los tienen todos. */
    public boolean hasPermission(Permission permission) {
        if (!permission.wellFormed()) {
            return false;
        }
        return globalAdmin || permissions.contains(Permission.WILDCARD) || permissions.contains(permission);
    }

    public boolean canRead(UUID organization) {
        return globalAdmin || effectiveOrganizationIds.contains(organization);
    }

    /** Puede escribir si la organización es efectiva y alguna concesión sobre ella es de acceso completo. */
    public boolean canWrite(UUID organization) {
        if (globalAdmin) {
            return true;
        }
        if (!effectiveOrganizationIds.contains(organization)) {
            return false;
        }
        return grants.stream().anyMatch(g -> g.organizationId().equals(organization) && g.level().canWrite());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AuthorizationContext other && tenantId.equals(other.tenantId)
                && subjectId.equals(other.subjectId) && subjectName.equals(other.subjectName)
                && actorKind == other.actorKind && actorPartyId.equals(other.actorPartyId)
                && globalAdmin == other.globalAdmin && grants.equals(other.grants)
                && permissions.equals(other.permissions)
                && requestedOrganizationIds.equals(other.requestedOrganizationIds)
                && effectiveOrganizationIds.equals(other.effectiveOrganizationIds)
                && policyVersion.equals(other.policyVersion) && correlationId.equals(other.correlationId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tenantId, subjectId, subjectName, actorKind, actorPartyId, globalAdmin, grants, permissions,
                requestedOrganizationIds, effectiveOrganizationIds, policyVersion, correlationId);
    }

    @Override
    public String toString() {
        return "AuthorizationContext[" + actorKind.text() + " " + subjectId + " " + GoText.quote(subjectName) + "]";
    }
}
