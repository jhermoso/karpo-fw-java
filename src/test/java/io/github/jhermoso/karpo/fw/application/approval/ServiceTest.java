package io.github.jhermoso.karpo.fw.application.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.PendingException;
import io.github.jhermoso.karpo.fw.domain.approval.Request;
import io.github.jhermoso.karpo.fw.domain.approval.RequestID;
import io.github.jhermoso.karpo.fw.domain.approval.Status;
import io.github.jhermoso.karpo.fw.domain.approval.Target;
import io.github.jhermoso.karpo.fw.testing.MemoryRepository;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ServiceTest {

    private static final Action ACTION = Action.parse("purchases.supplier.block");
    private static final Target TARGET = new Target("purchases.supplier", "42");

    private final MemoryRepository<RequestID, Request> repo = new MemoryRepository<>(new MemoryStore(),
            Request.AGGREGATE_TYPE, r -> Request.reconstitute(r.id(), r.state()));
    private final Service svc = new Service(repo);
    private final UUID requester = UUID.generate();
    private Request r;

    private static Context as(UUID party, Permission... perms) {
        AuthorizationContext c = AuthorizationContext.builder("t", UUID.generate(), "u", ActorKind.HUMAN)
                .actorPartyId(party).permissions(List.of(perms)).build();
        return Authz.withContext(Context.root(), c);
    }

    private void setup() {
        r = svc.request(as(requester), new RequestInput(UUID.generate(), ACTION, TARGET, Optional.empty(),
                Optional.of("impago"), Optional.empty()));
    }

    @Test
    void requestRecordsRequester() {
        setup();
        assertEquals(requester, r.requestedBy());
        assertEquals(Status.PENDING, r.status());
    }

    @Test
    void approveNeedsPermission() {
        setup();
        ForbiddenException e = assertThrows(ForbiddenException.class,
                () -> svc.approve(as(UUID.generate(), new Permission("Purchases.Supplier.Block")), r.id(), ""));
        assertEquals(true, e.getMessage().contains("permission Purchases.Supplier.ApproveBlock required"), e.getMessage());
        Request got = svc.approve(as(UUID.generate(), Approvals.approvePermission(ACTION)), r.id(), "ok");
        assertEquals(Status.APPROVED, got.status());
        Request stored = repo.get(Context.root(), r.id());
        assertEquals(Status.APPROVED, stored.status());
        assertEquals(2, stored.version());
    }

    @Test
    void approveNotByRequesterEvenWithPermission() {
        setup();
        assertThrows(RuleViolationException.class,
                () -> svc.approve(as(requester, Approvals.approvePermission(ACTION)), r.id(), ""));
    }

    @Test
    void rejectNeedsComment() {
        setup();
        Context ctx = as(UUID.generate(), Approvals.approvePermission(ACTION));
        assertThrows(RuleViolationException.class, () -> svc.reject(ctx, r.id(), ""));
        assertEquals(Status.REJECTED, svc.reject(ctx, r.id(), "sin justificante").status());
    }

    @Test
    void resolveTwice() {
        setup();
        Context ctx = as(UUID.generate(), Approvals.approvePermission(ACTION));
        svc.approve(ctx, r.id(), "");
        assertThrows(RuleViolationException.class, () -> svc.reject(ctx, r.id(), "tarde"));
    }

    @Test
    void cancelByRequesterWithoutPermission() {
        setup();
        assertEquals(Status.CANCELLED, svc.cancel(as(requester), r.id(), "").status());
    }

    @Test
    void noAuthorizationContext() {
        setup();
        UnauthorizedException e = assertThrows(UnauthorizedException.class, () -> svc.approve(Context.root(), r.id(), ""));
        assertEquals(true, e.getMessage().contains("no authorization context"));
        RequestInput in = new RequestInput(UUID.generate(), ACTION, TARGET, Optional.empty(), Optional.empty(),
                Optional.empty());
        assertThrows(UnauthorizedException.class, () -> svc.request(Context.root(), in));
    }

    @Test
    void requestOnePendingPerGroupAndTarget() {
        Context ctx = as(requester);
        Request first = svc.request(ctx, input("purchases.supplier.block"));
        ConflictException e = assertThrows(PendingException.class, () -> svc.request(ctx, input("purchases.supplier.unblock")));
        assertEquals(PendingException.class, e.getClass());
        svc.cancel(ctx, first.id(), "");
        svc.request(ctx, input("purchases.supplier.unblock"));
    }

    private static RequestInput input(String action) {
        return new RequestInput(UUID.generate(), Action.parse(action), TARGET, Optional.empty(), Optional.empty(),
                Optional.of(Request.GROUP_BLOCK));
    }
}
