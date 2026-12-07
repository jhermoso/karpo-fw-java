package io.github.jhermoso.karpo.fw.domain.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class RequestTest {

    private static final UUID COMPANY = UUID.generate();
    private static final UUID REQUESTER = UUID.generate();
    private static final UUID APPROVER = UUID.generate();
    private static final Target TARGET = new Target("t", "1");
    private static final Action ABC = new Action("a.b.c");
    private static final RawJson PAYLOAD = RawJson.of("{\"reason\":\"impago\"}");

    private static Request pending() {
        return Request.create(RequestID.generate(), COMPANY, new Action("purchases.supplier.block"),
                new Target("purchases.supplier", "42"), Optional.of(PAYLOAD), Optional.of("impago"), REQUESTER,
                Optional.empty());
    }

    private static Request create(UUID company, Action action, Target target, Optional<RawJson> payload, UUID by,
            Optional<String> group) {
        return Request.create(RequestID.generate(), company, action, target, payload, Optional.empty(), by, group);
    }

    private static void assertRule(String code, String message, Executable action) {
        RuleViolationException e = assertThrows(RuleViolationException.class, action);
        assertEquals(Optional.of(code), e.code());
        assertEquals(code + ": " + message, e.getMessage());
    }

    private static void assertInvalid(FieldError expected, Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertEquals(List.of(expected), e.errors());
    }

    @Test
    void newRaisesRequested() {
        Instant now = Instant.parse("2026-03-04T05:06:07Z");
        Request r;
        try (var _ = DomainClock.set(() -> now)) {
            r = pending();
        }
        assertEquals(Status.PENDING, r.status());
        List<Event> ev = r.pendingEvents();
        assertEquals(1, ev.size());
        assertEquals(Requested.TYPE, ev.get(0).eventType());
        assertEquals("approval.requested", Requested.TYPE);
        Requested requested = assertInstanceOf(Requested.class, ev.get(0));
        assertEquals(COMPANY, requested.company());
        assertEquals(new Action("purchases.supplier.block"), requested.action());
        assertEquals(new Target("purchases.supplier", "42"), requested.target());
        assertEquals(Optional.of(PAYLOAD), requested.payload());
        assertEquals(Optional.of("impago"), requested.reason());
        assertEquals(REQUESTER, requested.requestedBy());
        assertEquals(Optional.of("approval.request"), requested.meta().aggregateType());
        assertEquals(Optional.of(r.id().toString()), requested.meta().aggregateId());
        assertEquals(OptionalLong.of(1), requested.meta().aggregateVersion());
        assertEquals(now, requested.meta().occurredAt());

        State s = r.state();
        assertEquals(new State(COMPANY, new Action("purchases.supplier.block"), new Target("purchases.supplier", "42"),
                Optional.of(PAYLOAD), Optional.of("impago"), REQUESTER, now, Status.PENDING, Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty()), s);
        assertEquals(new Action("purchases.supplier.block"), r.action());
        assertEquals(COMPANY, r.company());
        assertEquals(REQUESTER, r.requestedBy());
        assertEquals("approval.request", r.aggregateType());
        assertEquals("approval.request", Request.AGGREGATE_TYPE);
    }

    @Test
    void newValidates() {
        assertInvalid(new FieldError("action", "invalid",
                        "validation failed: action \"block\" must be {context}.{resource}.{verb}"),
                () -> create(COMPANY, new Action("block"), TARGET, Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("target", "required", "target type and id are required"),
                () -> create(COMPANY, ABC, new Target("", ""), Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("payload", "invalid", "payload must be valid JSON"),
                () -> create(COMPANY, ABC, TARGET, Optional.of(RawJson.of("{")), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("company", "required", "company is required"),
                () -> create(UUID.NIL, ABC, TARGET, Optional.empty(), REQUESTER, Optional.empty()));
    }

    @Test
    void eachCheckOfCreateHasItsFieldCodeAndMessage() {
        assertInvalid(new FieldError("group", "invalid", "group must match [a-z][a-z0-9_]*"),
                () -> create(COMPANY, ABC, TARGET, Optional.empty(), REQUESTER, Optional.of("Bad")));
        assertInvalid(new FieldError("target", "invalid", "target type cannot contain ':'"),
                () -> create(COMPANY, ABC, new Target("a:b", "1"), Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("company", "required", "company is required"),
                () -> create(null, ABC, TARGET, Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("action", "invalid",
                        "validation failed: action \"a.B.c\" has an invalid segment \"B\""),
                () -> create(COMPANY, new Action("a.B.c"), TARGET, Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("target", "required", "target type and id are required"),
                () -> create(COMPANY, ABC, new Target("t", " \t"), Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("target", "required", "target type and id are required"),
                () -> create(COMPANY, ABC, new Target("  ", "1"), Optional.empty(), REQUESTER, Optional.empty()));
        assertInvalid(new FieldError("requestedBy", "required", "requester is required"),
                () -> create(COMPANY, ABC, TARGET, Optional.empty(), UUID.NIL, Optional.empty()));
        assertInvalid(new FieldError("requestedBy", "required", "requester is required"),
                () -> create(COMPANY, ABC, TARGET, Optional.empty(), null, Optional.empty()));
    }

    @Test
    void createReportsEveryProblemAtOnceInTheOrderOfGo() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> create(UUID.NIL, new Action("x"), new Target(":", ""), Optional.of(RawJson.of("nope")), UUID.NIL,
                        Optional.of("9")));
        assertEquals(List.of("group", "target", "company", "action", "target", "payload", "requestedBy"),
                e.errors().stream().map(FieldError::field).toList());
        assertEquals(List.of("invalid", "invalid", "required", "invalid", "required", "invalid", "required"),
                e.errors().stream().map(FieldError::code).toList());
    }

    @Test
    void createNormalizesReasonAndGroup() {
        Request r = Request.create(RequestID.generate(), COMPANY, ABC, TARGET, Optional.empty(), Optional.of("  why \n"),
                REQUESTER, Optional.of(""));
        assertEquals(Optional.of("why"), r.state().reason());
        assertEquals(Optional.empty(), r.state().group(), "an empty group is no group");
        assertEquals("a.b.c", r.group());
        assertEquals(Optional.empty(), r.state().payload());
        Request blank = Request.create(RequestID.generate(), COMPANY, ABC, TARGET, Optional.empty(), Optional.of("  "),
                REQUESTER, Optional.empty());
        assertEquals(Optional.empty(), blank.state().reason());
        assertEquals(Optional.empty(), ((Requested) blank.pendingEvents().get(0)).reason());
    }

    @Test
    void createRejectsNulls() {
        RequestID id = RequestID.generate();
        Optional<RawJson> none = Optional.empty();
        Optional<String> no = Optional.empty();
        assertThrows(io.github.jhermoso.karpo.fw.domain.InvalidIdentityException.class, () -> Request.create(null, COMPANY, ABC, TARGET, none, no, REQUESTER, no));
        assertThrows(NullPointerException.class, () -> Request.create(id, COMPANY, null, TARGET, none, no, REQUESTER, no));
        assertThrows(NullPointerException.class, () -> Request.create(id, COMPANY, ABC, null, none, no, REQUESTER, no));
        assertThrows(NullPointerException.class, () -> Request.create(id, COMPANY, ABC, TARGET, null, no, REQUESTER, no));
        assertThrows(NullPointerException.class, () -> Request.create(id, COMPANY, ABC, TARGET, none, null, REQUESTER, no));
        assertThrows(NullPointerException.class, () -> Request.create(id, COMPANY, ABC, TARGET, none, no, REQUESTER, null));
        assertThrows(NullPointerException.class, () -> Request.reconstitute(id, null));
        Request r = pending();
        assertThrows(NullPointerException.class, () -> r.approve(APPROVER, null));
        assertThrows(NullPointerException.class, () -> r.reject(APPROVER, null));
        assertThrows(NullPointerException.class, () -> r.cancel(REQUESTER, null));
        assertThrows(NullPointerException.class, () -> Request.pendingKeyFor(null, TARGET));
        assertThrows(NullPointerException.class, () -> Request.pendingKeyFor("g", null));
    }

    @Test
    void approveRaisesApprovedWithPayload() {
        Request r = pending();
        Instant now = Instant.parse("2026-03-04T05:06:07Z");
        try (var _ = DomainClock.set(() -> now)) {
            r.approve(APPROVER, "  ok ");
        }
        List<Event> ev = r.pendingEvents();
        assertEquals(2, ev.size());
        Approved a = assertInstanceOf(Approved.class, ev.get(ev.size() - 1));
        assertEquals("approval.approved", a.eventType());
        assertEquals(APPROVER, a.resolvedBy());
        assertEquals(new Action("purchases.supplier.block"), a.action());
        assertEquals(Optional.of(PAYLOAD), a.payload());
        assertEquals(COMPANY, a.company());
        assertEquals(new Target("purchases.supplier", "42"), a.target());
        assertEquals(REQUESTER, a.requestedBy());
        assertEquals(Optional.of("ok"), a.comment());
        assertEquals(now, a.meta().occurredAt());
        State s = r.state();
        assertEquals(Status.APPROVED, s.status());
        assertEquals(Optional.of(now), s.resolvedAt());
        assertEquals(Optional.of(APPROVER), s.resolvedBy());
        assertEquals(Optional.of("ok"), s.comment());
        assertEquals(Optional.of("impago"), s.reason(), "the rest of the state is kept");
        assertEquals(REQUESTER, s.requestedBy());
    }

    @Test
    void approveWithoutCommentLeavesItAbsent() {
        Request r = pending();
        r.approve(APPROVER, "");
        assertEquals(Optional.empty(), r.state().comment());
        assertEquals(Optional.empty(), ((Approved) r.pendingEvents().get(1)).comment());
    }

    @Test
    void requesterCannotResolve() {
        Request r = pending();
        assertRule(Request.CODE_SELF_RESOLUTION, "the requester cannot approve their own request",
                () -> r.approve(REQUESTER, ""));
        assertRule(Request.CODE_SELF_RESOLUTION, "the requester cannot reject their own request",
                () -> r.reject(REQUESTER, "no"));
        assertEquals("approval.self_resolution", Request.CODE_SELF_RESOLUTION);
        assertEquals(Status.PENDING, r.status());
        assertEquals(1, r.pendingEvents().size(), "nothing was raised");
    }

    @Test
    void rejectNeedsComment() {
        Request r = pending();
        assertRule(Request.CODE_COMMENT_REQUIRED, "a rejection needs a comment", () -> r.reject(APPROVER, "  "));
        assertEquals("approval.comment_required", Request.CODE_COMMENT_REQUIRED);
        assertEquals(Status.PENDING, r.status());
        r.reject(APPROVER, "sin justificante");
        assertEquals(Status.REJECTED, r.status());
        Rejected ev = assertInstanceOf(Rejected.class, r.pendingEvents().get(1));
        assertEquals("approval.rejected", ev.eventType());
        assertEquals(Optional.of("sin justificante"), ev.comment());
        assertEquals(APPROVER, ev.resolvedBy());
        assertEquals(REQUESTER, ev.requestedBy());
        assertEquals(COMPANY, ev.company());
        assertEquals(Optional.of(PAYLOAD), ev.payload());
        assertEquals(new Target("purchases.supplier", "42"), ev.target());
        assertEquals(new Action("purchases.supplier.block"), ev.action());
    }

    @Test
    void cancelOnlyRequester() {
        Request r = pending();
        assertRule(Request.CODE_NOT_REQUESTER, "only the requester can cancel the request", () -> r.cancel(APPROVER, ""));
        assertEquals("approval.not_requester", Request.CODE_NOT_REQUESTER);
        r.cancel(REQUESTER, "ya no hace falta");
        assertEquals(Status.CANCELLED, r.status());
        Cancelled ev = assertInstanceOf(Cancelled.class, r.pendingEvents().get(1));
        assertEquals("approval.cancelled", ev.eventType());
        assertEquals(Optional.of("ya no hace falta"), ev.comment());
        assertEquals(REQUESTER, ev.resolvedBy());
        assertEquals(REQUESTER, ev.requestedBy());
        assertEquals(COMPANY, ev.company());
        assertEquals(Optional.of(PAYLOAD), ev.payload());
        assertEquals(new Target("purchases.supplier", "42"), ev.target());
        assertEquals(new Action("purchases.supplier.block"), ev.action());
    }

    @Test
    void resolvedOnlyOnce() {
        Request r = pending();
        r.approve(APPROVER, "");
        String message = "approval request is already approved";
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.approve(UUID.generate(), ""));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.reject(UUID.generate(), "x"));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.cancel(REQUESTER, ""));
        assertEquals("approval.already_resolved", Request.CODE_ALREADY_RESOLVED);
        // Ya resuelta, manda esa regla sobre cualquier otra.
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.approve(REQUESTER, ""));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.reject(REQUESTER, ""));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.reject(APPROVER, ""));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.cancel(APPROVER, ""));
        assertRule(Request.CODE_ALREADY_RESOLVED, message, () -> r.approve(null, ""));
        assertEquals(Status.APPROVED, r.status());
        assertEquals(2, r.pendingEvents().size());

        Request rejected = pending();
        rejected.reject(APPROVER, "no");
        assertRule(Request.CODE_ALREADY_RESOLVED, "approval request is already rejected",
                () -> rejected.cancel(REQUESTER, ""));
        Request cancelled = pending();
        cancelled.cancel(REQUESTER, "");
        assertRule(Request.CODE_ALREADY_RESOLVED, "approval request is already cancelled",
                () -> cancelled.approve(APPROVER, ""));
    }

    @Test
    void aMissingResolverIsAValidationError() {
        FieldError expected = new FieldError("by", "required", "resolver is required");
        assertInvalid(expected, () -> pending().approve(UUID.NIL, ""));
        assertInvalid(expected, () -> pending().approve(null, ""));
        assertInvalid(expected, () -> pending().reject(UUID.NIL, "no"));
        assertInvalid(expected, () -> pending().reject(null, "no"));
        Request r = pending();
        assertRule(Request.CODE_NOT_REQUESTER, "only the requester can cancel the request", () -> r.cancel(null, ""));
        assertEquals(Status.PENDING, r.status());
    }

    @Test
    void pendingKey() {
        Request r = pending();
        assertEquals("purchases.supplier.block", r.group());
        assertEquals("purchases.supplier.block:purchases.supplier:42", r.pendingKey());
        Request g = Request.create(RequestID.generate(), COMPANY, new Action("purchases.supplier.unblock"),
                new Target("purchases.supplier", "42"), Optional.empty(), Optional.empty(), REQUESTER,
                Optional.of(Request.GROUP_BLOCK));
        assertEquals("block", Request.GROUP_BLOCK);
        assertEquals("block", g.group());
        assertEquals("block:purchases.supplier:42", g.pendingKey());
        assertEquals("g:t:1", Request.pendingKeyFor("g", TARGET));
        g.cancel(REQUESTER, "");
        assertEquals(g.id().toString(), g.pendingKey());
        assertInvalid(new FieldError("group", "invalid", "group must match [a-z][a-z0-9_]*"),
                () -> Request.create(RequestID.generate(), COMPANY, new Action("purchases.supplier.block"), TARGET,
                        Optional.empty(), Optional.empty(), REQUESTER, Optional.of("Bad:group")));
    }

    @Test
    void reconstituteNeitherValidatesNorRaises() {
        RequestID id = RequestID.generate();
        State state = new State(UUID.NIL, new Action("not an action"), new Target("", ""), Optional.of(RawJson.of("{")),
                Optional.empty(), UUID.NIL, Instant.EPOCH, Status.REJECTED, Optional.of(APPROVER),
                Optional.of(Instant.EPOCH), Optional.of("no"), Optional.of("G"));
        Request r = Request.reconstitute(id, state);
        assertSame(state, r.state());
        assertEquals(id, r.id());
        assertTrue(r.pendingEvents().isEmpty());
        assertEquals(Status.REJECTED, r.status());
        assertEquals("G", r.group());
        assertEquals(id.toString(), r.pendingKey());
        State emptyGroup = new State(COMPANY, ABC, TARGET, Optional.empty(), Optional.empty(), REQUESTER, Instant.EPOCH,
                Status.PENDING, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(""));
        assertEquals("a.b.c", Request.reconstitute(id, emptyGroup).group(), "an empty group is the action");
        assertEquals("a.b.c:t:1", Request.reconstitute(id, emptyGroup).pendingKey());
    }

    @Test
    void theIdentifierAndTheSubsentinel() {
        UUID value = UUID.generate();
        assertEquals(new RequestID(value), new RequestID(value));
        assertEquals(value, new RequestID(value).baseUuid());
        assertNotEquals(RequestID.generate(), RequestID.generate());
        PendingException e = new PendingException();
        assertEquals("conflict: approval.pending: there is already a pending request for this target", e.getMessage());
        assertInstanceOf(ConflictException.class, e);
    }

    @Test
    void recordsRejectNulls() {
        assertThrows(NullPointerException.class, () -> new Target(null, "1"));
        assertThrows(NullPointerException.class, () -> new Target("t", null));
        assertThrows(NullPointerException.class, () -> new Action(null));
        Request r = pending();
        State s = r.state();
        Requested q = (Requested) r.pendingEvents().get(0);
        r.approve(APPROVER, "");
        Approved a = (Approved) r.pendingEvents().get(1);
        assertThrows(NullPointerException.class, () -> new Requested(null, q.company(), q.action(), q.target(), q.payload(), q.reason(), q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), null, q.action(), q.target(), q.payload(), q.reason(), q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), q.company(), null, q.target(), q.payload(), q.reason(), q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), q.company(), q.action(), null, q.payload(), q.reason(), q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), q.company(), q.action(), q.target(), null, q.reason(), q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), q.company(), q.action(), q.target(), q.payload(), null, q.requestedBy()));
        assertThrows(NullPointerException.class, () -> new Requested(q.meta(), q.company(), q.action(), q.target(), q.payload(), q.reason(), null));
        for (int i = 0; i < 8; i++) {
            int k = i;
            assertThrows(NullPointerException.class, () -> new Approved(k == 0 ? null : a.meta(), k == 1 ? null : a.company(),
                    k == 2 ? null : a.action(), k == 3 ? null : a.target(), k == 4 ? null : a.payload(),
                    k == 5 ? null : a.requestedBy(), k == 6 ? null : a.resolvedBy(), k == 7 ? null : a.comment()));
            assertThrows(NullPointerException.class, () -> new Rejected(k == 0 ? null : a.meta(), k == 1 ? null : a.company(),
                    k == 2 ? null : a.action(), k == 3 ? null : a.target(), k == 4 ? null : a.payload(),
                    k == 5 ? null : a.requestedBy(), k == 6 ? null : a.resolvedBy(), k == 7 ? null : a.comment()));
            assertThrows(NullPointerException.class, () -> new Cancelled(k == 0 ? null : a.meta(), k == 1 ? null : a.company(),
                    k == 2 ? null : a.action(), k == 3 ? null : a.target(), k == 4 ? null : a.payload(),
                    k == 5 ? null : a.requestedBy(), k == 6 ? null : a.resolvedBy(), k == 7 ? null : a.comment()));
        }
        for (int i = 0; i < 12; i++) {
            int k = i;
            assertThrows(NullPointerException.class, () -> new State(k == 0 ? null : s.company(), k == 1 ? null : s.action(),
                    k == 2 ? null : s.target(), k == 3 ? null : s.payload(), k == 4 ? null : s.reason(),
                    k == 5 ? null : s.requestedBy(), k == 6 ? null : s.requestedAt(), k == 7 ? null : s.status(),
                    k == 8 ? null : s.resolvedBy(), k == 9 ? null : s.resolvedAt(), k == 10 ? null : s.comment(),
                    k == 11 ? null : s.group()));
        }
    }
}
