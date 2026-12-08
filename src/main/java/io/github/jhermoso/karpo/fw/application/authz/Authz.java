package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.Spec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** El contexto de autorización dentro del {@link Context} y las comprobaciones que se hacen con él. */
public final class Authz {

    private static final Context.Key<AuthorizationContext> KEY = Context.Key.of("authz.context");

    /** El orden de las cadenas de Go: byte a byte sobre UTF-8. */
    private static final Comparator<String> GO_ORDER =
            (a, b) -> Arrays.compareUnsigned(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));

    private Authz() {
    }

    public static Context withContext(Context ctx, AuthorizationContext authz) {
        return ctx.with(KEY, authz);
    }

    public static Optional<AuthorizationContext> fromContext(Context ctx) {
        return ctx.get(KEY);
    }

    /**
     * Exige el permiso.
     *
     * @throws UnauthorizedException si no hay contexto de autorización
     * @throws ForbiddenException si no tiene el permiso
     */
    public static void require(Context ctx, Permission permission) {
        AuthorizationContext c = fromContext(ctx).orElseThrow(() -> new UnauthorizedException("no authorization context"));
        if (!c.hasPermission(permission)) {
            throw new ForbiddenException("permission " + permission + " required");
        }
    }

    /**
     * Exige poder escribir en la organización.
     *
     * @throws UnauthorizedException si no hay contexto de autorización
     * @throws ForbiddenException si la organización queda fuera de lo que puede escribir
     */
    public static void requireWrite(Context ctx, UUID organization) {
        AuthorizationContext c = fromContext(ctx).orElseThrow(() -> new UnauthorizedException("no authorization context"));
        if (!c.canWrite(organization)) {
            throw new ForbiddenException("organization outside the writable scope");
        }
    }

    /**
     * La especificación que limita una consulta a lo que el contexto puede ver: nada si no hay
     * contexto, todo si es administrador global, y si no, lo de sus organizaciones efectivas.
     */
    public static <T, I> Spec<T> scopeSpec(Context ctx, Field<T, I> owner, Function<UUID, I> wrap) {
        Optional<AuthorizationContext> c = fromContext(ctx);
        if (c.isEmpty()) {
            return Spec.none();
        }
        if (c.get().isGlobalAdmin()) {
            return Spec.all();
        }
        return owner.in(c.get().effectiveOrganizationIds().stream().map(wrap).toList());
    }

    /**
     * La versión de la política de un sujeto: cambia cuando cambia algo de lo que tiene concedido.
     * No depende del orden en que vengan roles, permisos ni concesiones.
     */
    public static String policyVersion(boolean active, List<String> roles, List<Permission> permissions,
            List<Grant> grants) {
        String r = String.join(",", roles.stream().sorted(GO_ORDER).toList());
        String p = String.join(",", permissions.stream().map(Permission::value).sorted(GO_ORDER).toList());
        String g = String.join(",", grants.stream()
                .map(x -> x.organizationId() + ":" + x.level().text() + ":" + x.includeSubsidiaries())
                .sorted(GO_ORDER).toList());
        String text = "active=" + active + "|roles=" + r + "|perms=" + p + "|grants=" + g;
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }

    /**
     * El contexto de un servicio: sus permisos bien formados (nunca el comodín), sin concesiones ni
     * organizaciones.
     *
     * @throws io.github.jhermoso.karpo.fw.domain.ValidationException si el servicio no tiene sujeto o nombre
     */
    public static AuthorizationContext servicePrincipalContext(String tenant, ServicePrincipal sp, Request request) {
        List<Permission> permissions = sp.permissions().stream()
                .filter(p -> !p.equals(Permission.WILDCARD) && p.wellFormed()).toList();
        AuthorizationContext.Builder b = AuthorizationContext
                .builder(tenant, sp.subject(), sp.name(), ActorKind.SERVICE)
                .actorPartyId(sp.subject())
                .permissions(permissions)
                .requestedOrganizations(request.requestedOrganizations().orElse(List.of()))
                .effectiveOrganizations(List.of())
                .policyVersion(policyVersion(true, List.of(), permissions, List.of()));
        request.correlationId().ifPresent(b::correlationId);
        return b.build();
    }
}
