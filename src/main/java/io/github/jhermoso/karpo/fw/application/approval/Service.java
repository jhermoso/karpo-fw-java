package io.github.jhermoso.karpo.fw.application.approval;

import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.Repository;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.approval.PendingException;
import io.github.jhermoso.karpo.fw.domain.approval.Request;
import io.github.jhermoso.karpo.fw.domain.approval.RequestID;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Pide y resuelve solicitudes. El actor sale del contexto de autorización. Los eventos quedan
 * pendientes en el agregado: los despacha quien orqueste la unidad de trabajo.
 *
 * <p><strong>Concurrencia:</strong> ninguna propia; dos peticiones simultáneas del mismo grupo y
 * objetivo pueden guardarse las dos (lo cierra la persistencia con su índice único).
 */
public final class Service {

    private final Repository<RequestID, Request> repo;

    public Service(Repository<RequestID, Request> repo) {
        this.repo = Objects.requireNonNull(repo, "repo");
    }

    private static AuthorizationContext actor(Context ctx) {
        return Authz.fromContext(ctx).orElseThrow(() -> new UnauthorizedException("no authorization context"));
    }

    /**
     * Crea una solicitud pendiente a nombre del actor.
     *
     * @throws PendingException si ya hay una pendiente del mismo grupo sobre el mismo objetivo
     */
    public Request request(Context ctx, RequestInput in) {
        Objects.requireNonNull(in, "in");
        UUID by = actor(ctx).actor().partyId();
        Request r = Request.create(RequestID.generate(), in.company(), in.action(), in.target(), in.payload(),
                in.reason(), by, in.group());
        if (repo.exists(ctx, Approvals.PENDING_KEY_FIELD.eq(r.pendingKey()))) {
            throw new PendingException();
        }
        repo.save(ctx, r);
        return r;
    }

    /** Aprueba: exige el permiso de aprobar la acción y que el actor no sea el solicitante. */
    public Request approve(Context ctx, RequestID id, String comment) {
        return resolve(ctx, id, true, (r, by) -> r.approve(by, comment));
    }

    /** Rechaza con comentario: el mismo permiso que aprobar. */
    public Request reject(Context ctx, RequestID id, String comment) {
        return resolve(ctx, id, true, (r, by) -> r.reject(by, comment));
    }

    /** Retira la solicitud: sólo su solicitante, sin permiso adicional. */
    public Request cancel(Context ctx, RequestID id, String comment) {
        return resolve(ctx, id, false, (r, by) -> r.cancel(by, comment));
    }

    private Request resolve(Context ctx, RequestID id, boolean needsPermission, BiConsumer<Request, UUID> fn) {
        Objects.requireNonNull(id, "id");
        AuthorizationContext c = actor(ctx);
        UUID by = c.actor().partyId();
        Request r = repo.get(ctx, id);
        if (needsPermission) {
            Permission p = Approvals.approvePermission(r.action());
            if (!c.hasPermission(p)) {
                throw new ForbiddenException("permission " + p + " required");
            }
        }
        fn.accept(r, by);
        repo.save(ctx, r);
        return r;
    }
}
