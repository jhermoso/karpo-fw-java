package io.github.jhermoso.karpo.fw.application.authz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.Fields;
import io.github.jhermoso.karpo.fw.domain.spec.Spec;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.testing.Golden;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

class AuthzTest {

    private static final UUID ORG_A = UUID.generate();
    private static final UUID ORG_B = UUID.generate();
    private static final UUID ORG_C = UUID.generate();
    private static final UUID SUBJECT = UUID.generate();
    private static final UUID PARTY = UUID.generate();
    private static final Permission CREATE = Permission.parse("Parties.Party.Create");
    private static final List<Grant> GRANTS =
            List.of(new Grant(ORG_A, AccessLevel.FULL, false), new Grant(ORG_B, AccessLevel.READ_ONLY, false));

    private static AuthorizationContext.Builder builder(String tenant, UUID subject, String name, ActorKind kind) {
        return AuthorizationContext.builder(tenant, subject, name, kind).actorPartyId(PARTY).grants(GRANTS)
                .permissions(List.of(CREATE));
    }

    private static AuthorizationContext human(UnaryOperator<AuthorizationContext.Builder> mutate) {
        return mutate.apply(builder("t", SUBJECT, "ana", ActorKind.HUMAN)).build();
    }

    private static AuthorizationContext human() {
        return human(b -> b);
    }

    /** {@code TestPermissionCodes}. */
    @Test
    void permissionCodes() {
        Map<String, Boolean> cases = Map.of("Parties.Party.Create", true, "*.*.*", true, "Parties.Party", false,
                "Parties..Create", false, "a.b.c.d", false, "", false, "a. .c", false, "a.b.", false, ".b.c", false);
        cases.forEach((code, want) -> assertEquals(want, new Permission(code).wellFormed(), code));
        assertEquals(CREATE, Permission.of("Parties", "Party", "Create"));
        assertEquals("Parties.Party.Create", CREATE.toString());
        assertEquals(new Permission("*.*.*"), Permission.WILDCARD);
        IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> Permission.parse("Parties.Create"));
        assertEquals("authz: malformed permission \"Parties.Create\", expected {Subdomain}.{Resource}.{Action}",
                e.getMessage());
        assertThrows(NullPointerException.class, () -> new Permission(null));
        assertEquals(new Permission("A.B.C"), Permission.parse("A.B.C"));
    }

    /** {@code TestNewContext_Invariants}. */
    @Test
    void contextInvariants() {
        ValidationException noParty = assertThrows(ValidationException.class,
                () -> AuthorizationContext.builder("t", SUBJECT, "ana", ActorKind.HUMAN).build());
        assertEquals("validation failed: a human actor requires a party id (contract v1, invariant 5)",
                noParty.getMessage());
        assertThrows(ValidationException.class,
                () -> AuthorizationContext.builder("t", SUBJECT, "ana", ActorKind.HUMAN).actorPartyId(UUID.NIL).build());
        ValidationException outside = assertThrows(ValidationException.class,
                () -> human(b -> b.grants(List.of(new Grant(ORG_A, AccessLevel.RESTRICTED, false)))
                        .effectiveOrganizations(List.of(ORG_C))));
        assertEquals(
                "validation failed: effective organizations must be a subset of the grants (contract v1, invariant 2)",
                outside.getMessage());
        ValidationException noSubject = assertThrows(ValidationException.class,
                () -> AuthorizationContext.builder("t", UUID.NIL, "ana", ActorKind.SERVICE).build());
        assertEquals("validation failed: subject and name are required", noSubject.getMessage());
        assertThrows(ValidationException.class,
                () -> AuthorizationContext.builder("t", SUBJECT, " \t", ActorKind.SERVICE).build());

        assertEquals(List.of(ORG_A, ORG_B), human().effectiveOrganizationIds());
        AuthorizationContext scoped = human(b -> b.requestedOrganizations(List.of(ORG_B, ORG_C)));
        assertEquals(List.of(ORG_B), scoped.effectiveOrganizationIds());
        assertEquals(List.of(ORG_B, ORG_C), scoped.requestedOrganizationIds());
        // Dichas a mano, valen si están concedidas (también la lista vacía).
        assertEquals(List.of(), human(b -> b.effectiveOrganizations(List.of())).effectiveOrganizationIds());
        assertEquals(List.of(ORG_B), human(b -> b.effectiveOrganizations(List.of(ORG_B))).effectiveOrganizationIds());
    }

    @Test
    void effectiveOrganizationsKeepGrantOrderWithoutRepeats() {
        List<Grant> grants = List.of(new Grant(ORG_B, AccessLevel.FULL, false),
                new Grant(ORG_A, AccessLevel.FULL, false), new Grant(ORG_B, AccessLevel.READ_ONLY, true));
        assertEquals(List.of(ORG_B, ORG_A), AuthorizationContext.effectiveOrganizations(grants, List.of()));
        assertEquals(List.of(ORG_A), AuthorizationContext.effectiveOrganizations(grants, List.of(ORG_C, ORG_A)));
        assertEquals(List.of(), AuthorizationContext.effectiveOrganizations(grants, List.of(ORG_C)));
        assertEquals(List.of(), AuthorizationContext.effectiveOrganizations(List.of(), List.of()));
    }

    @Test
    void contextIsAnImmutableValue() {
        List<Grant> grants = new ArrayList<>(GRANTS);
        List<Permission> permissions = new ArrayList<>(List.of(CREATE));
        List<UUID> requested = new ArrayList<>(List.of(ORG_A));
        AuthorizationContext c = AuthorizationContext.builder("t", SUBJECT, "ana", ActorKind.HUMAN)
                .actorPartyId(PARTY).grants(grants).permissions(permissions).requestedOrganizations(requested)
                .globalAdmin(true).policyVersion("v1").correlationId("c-1").build();
        grants.clear();
        permissions.clear();
        requested.clear();
        assertEquals(GRANTS, c.grants());
        assertEquals(List.of(CREATE), c.permissions());
        assertEquals(List.of(ORG_A), c.requestedOrganizationIds());
        assertEquals(List.of(ORG_A), c.effectiveOrganizationIds());
        assertThrows(UnsupportedOperationException.class, () -> c.grants().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.permissions().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.requestedOrganizationIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> c.effectiveOrganizationIds().clear());
        assertEquals("t", c.tenantId());
        assertEquals(SUBJECT, c.subjectId());
        assertEquals("ana", c.subjectName());
        assertEquals(ActorKind.HUMAN, c.actorKind());
        assertEquals(Optional.of(PARTY), c.actorPartyId());
        assertTrue(c.isGlobalAdmin());
        assertEquals("v1", c.policyVersion());
        assertEquals(Optional.of("c-1"), c.correlationId());
        assertEquals(Optional.empty(), human().correlationId());
        assertEquals("", human().policyVersion());
        assertEquals(Actor.of(PARTY, "ana"), c.actor());
        assertEquals("AuthorizationContext[human " + SUBJECT + " \"ana\"]", c.toString());
        assertEquals(Optional.empty(), human(b -> b.correlationId("")).correlationId());
    }

    @Test
    void contextEqualityLooksAtEveryPart() {
        UnaryOperator<AuthorizationContext.Builder> same =
                b -> b.requestedOrganizations(List.of(ORG_A)).policyVersion("v").correlationId("c");
        AuthorizationContext base = human(same);
        assertEquals(base, human(same));
        assertEquals(base.hashCode(), human(same).hashCode());
        assertNotEquals(base, human(b -> same.apply(b).globalAdmin(true)));
        assertNotEquals(base, human(b -> same.apply(b).grants(List.of(GRANTS.get(0)))));
        assertNotEquals(base, human(b -> same.apply(b).permissions(List.of())));
        assertNotEquals(base, human(b -> same.apply(b).requestedOrganizations(List.of(ORG_A, ORG_C))));
        assertNotEquals(base, human(b -> same.apply(b).effectiveOrganizations(List.of())));
        assertNotEquals(base, human(b -> same.apply(b).policyVersion("w")));
        assertNotEquals(base, human(b -> same.apply(b).correlationId("d")));
        assertNotEquals(base, human(b -> same.apply(b).actorPartyId(UUID.generate())));
        assertNotEquals(base, same.apply(builder("t", SUBJECT, "ana", ActorKind.SYSTEM)).build());
        assertNotEquals(base, same.apply(builder("u", SUBJECT, "ana", ActorKind.HUMAN)).build());
        assertNotEquals(base, same.apply(builder("t", UUID.generate(), "ana", ActorKind.HUMAN)).build());
        assertNotEquals(base, same.apply(builder("t", SUBJECT, "eva", ActorKind.HUMAN)).build());
        assertNotEquals(base, "something else");
        assertNotEquals(human().hashCode(), base.hashCode());
    }

    /** {@code TestHasPermission}. */
    @Test
    void hasPermission() {
        AuthorizationContext c = human();
        assertTrue(c.hasPermission(CREATE));
        assertFalse(c.hasPermission(new Permission("Parties.Party.Delete")));
        assertFalse(c.hasPermission(new Permission("Parties.Party")));
        AuthorizationContext w = human(b -> b.permissions(List.of(Permission.WILDCARD)));
        assertTrue(w.hasPermission(new Permission("Any.Thing.Here")));
        assertFalse(w.hasPermission(new Permission("malformed")));
        AuthorizationContext g = human(b -> b.globalAdmin(true).permissions(List.of()));
        assertTrue(g.hasPermission(new Permission("Any.Thing.Here")));
        assertFalse(g.hasPermission(new Permission("malformed")));
    }

    /** {@code TestAccessLevels_P2}. */
    @Test
    void accessLevels() {
        assertEquals(AccessLevel.FULL, AccessLevel.parse("Full"));
        assertEquals(AccessLevel.READ_ONLY, AccessLevel.parse("ReadOnly"));
        assertEquals(AccessLevel.RESTRICTED, AccessLevel.parse("Restricted"));
        assertEquals(AccessLevel.RESTRICTED, AccessLevel.parse("bogus"));
        assertEquals(AccessLevel.RESTRICTED, AccessLevel.parse(""));
        assertEquals(List.of("Full", "ReadOnly", "Restricted"),
                List.of(AccessLevel.values()).stream().map(AccessLevel::text).toList());
        assertTrue(AccessLevel.FULL.canWrite());
        assertFalse(AccessLevel.READ_ONLY.canWrite());
        assertFalse(AccessLevel.RESTRICTED.canWrite());

        List<Grant> grants = new ArrayList<>(GRANTS);
        grants.add(new Grant(ORG_C, AccessLevel.RESTRICTED, true));
        AuthorizationContext c = human(b -> b.grants(grants));
        assertTrue(c.canRead(ORG_A) && c.canWrite(ORG_A));
        assertTrue(c.canRead(ORG_B) && !c.canWrite(ORG_B));
        assertTrue(c.canRead(ORG_C) && !c.canWrite(ORG_C));
        UUID stranger = UUID.generate();
        assertFalse(c.canRead(stranger) || c.canWrite(stranger));
        AuthorizationContext scoped = human(b -> b.requestedOrganizations(List.of(ORG_B)));
        assertFalse(scoped.canWrite(ORG_A));
        assertFalse(scoped.canRead(ORG_A));
        AuthorizationContext admin = human(b -> b.globalAdmin(true));
        assertTrue(admin.canRead(stranger) && admin.canWrite(stranger));
    }

    @Test
    void enumsCarryTheirWireText() {
        assertEquals(List.of("human", "service", "system"),
                List.of(ActorKind.values()).stream().map(ActorKind::text).toList());
        assertEquals(List.of("allow", "deny", "indeterminate"),
                List.of(Outcome.values()).stream().map(Outcome::text).toList());
    }

    /** {@code TestRequire}. */
    @Test
    void require() {
        Context root = Context.root();
        assertEquals("unauthorized: no authorization context",
                assertThrows(UnauthorizedException.class, () -> Authz.require(root, CREATE)).getMessage());
        assertEquals("unauthorized: no authorization context",
                assertThrows(UnauthorizedException.class, () -> Authz.requireWrite(root, ORG_A)).getMessage());
        assertEquals(Optional.empty(), Authz.fromContext(root));
        AuthorizationContext c = human();
        Context ctx = Authz.withContext(root, c);
        assertSame(c, Authz.fromContext(ctx).orElseThrow());
        Authz.require(ctx, CREATE);
        assertEquals("forbidden: permission Parties.Party.Delete required", assertThrows(ForbiddenException.class,
                () -> Authz.require(ctx, new Permission("Parties.Party.Delete"))).getMessage());
        Authz.requireWrite(ctx, ORG_A);
        assertEquals("forbidden: organization outside the writable scope",
                assertThrows(ForbiddenException.class, () -> Authz.requireWrite(ctx, ORG_B)).getMessage());
    }

    /** {@code TestResolutionErrors}. */
    @Test
    void resolutionErrors() {
        RuntimeException incomplete = Resolution.denied(Resolution.REASON_INCOMPLETE_PRINCIPAL).error().orElseThrow();
        assertEquals(UnauthorizedException.class, incomplete.getClass());
        assertEquals("unauthorized: incomplete-principal", incomplete.getMessage());
        RuntimeException inactive = Resolution.denied(Resolution.REASON_INACTIVE_USER).error().orElseThrow();
        assertEquals(ForbiddenException.class, inactive.getClass());
        assertEquals("forbidden: inactive-user", inactive.getMessage());
        RuntimeException down = Resolution.undetermined("down").error().orElseThrow();
        assertEquals(IndeterminateException.class, down.getClass());
        assertEquals("authorization indeterminate: down", down.getMessage());
        AuthorizationContext c = human();
        assertEquals(Optional.empty(), Resolution.allowed(c).error());
        assertSame(c, Resolution.allowed(c).orThrow());
        assertThrows(ForbiddenException.class, () -> Resolution.denied("locked-user").orThrow());
        assertThrows(IndeterminateException.class, () -> Resolution.undetermined("x").orThrow());
        assertEquals(Optional.empty(), Resolution.denied("").reason());
        assertEquals(Optional.empty(), Resolution.undetermined("").reason());
        assertEquals(Outcome.DENY, Resolution.denied("r").outcome());
        assertEquals(Optional.of("r"), Resolution.denied("r").reason());
        assertEquals(Optional.empty(), Resolution.denied("r").context());
        assertEquals(Outcome.INDETERMINATE, Resolution.undetermined("r").outcome());
        assertEquals(Optional.of("r"), Resolution.undetermined("r").reason());
        assertEquals(Outcome.ALLOW, Resolution.allowed(c).outcome());
        assertEquals(Optional.of(c), Resolution.allowed(c).context());
        assertEquals(
                List.of("incomplete-principal", "unknown-subject", "inactive-user", "locked-user",
                        "unknown-service-principal"),
                List.of(Resolution.REASON_INCOMPLETE_PRINCIPAL, Resolution.REASON_UNKNOWN_SUBJECT,
                        Resolution.REASON_INACTIVE_USER, Resolution.REASON_LOCKED_USER,
                        Resolution.REASON_UNKNOWN_SERVICE));
        assertEquals("unauthorized: no credentials", new NoCredentialsException().getMessage());
        assertEquals("unauthorized: invalid credentials", new InvalidCredentialsException().getMessage());
    }

    /** {@code TestServicePrincipalContext_DropsWildcard}. */
    @Test
    void servicePrincipalContextDropsTheWildcard() {
        Permission read = new Permission("Billing.Invoice.Read");
        ServicePrincipal sp = new ServicePrincipal(UUID.generate(), "billing", List.of(Permission.WILDCARD, read));
        AuthorizationContext c = Authz.servicePrincipalContext("t", sp,
                new Request("", Optional.of(List.of(ORG_A)), Optional.of("c-9")));
        assertFalse(c.isGlobalAdmin());
        assertFalse(c.hasPermission(CREATE));
        assertTrue(c.hasPermission(read));
        assertEquals(List.of(read), c.permissions());
        assertEquals(List.of(), c.effectiveOrganizationIds());
        assertEquals(ActorKind.SERVICE, c.actorKind());
        assertEquals("t", c.tenantId());
        assertEquals("billing", c.subjectName());
        assertEquals(sp.subject(), c.subjectId());
        assertEquals(Optional.of("c-9"), c.correlationId());
    }

    /** {@code TestPolicyVersion_IsDeterministic}. */
    @Test
    void policyVersionIsDeterministic() {
        List<Permission> ordered = List.of(new Permission("A.B.C"), new Permission("X.Y.Z"));
        String a = Authz.policyVersion(true, List.of("b", "a"),
                List.of(new Permission("X.Y.Z"), new Permission("A.B.C")), GRANTS);
        String b = Authz.policyVersion(true, List.of("a", "b"), ordered, List.of(GRANTS.get(1), GRANTS.get(0)));
        assertEquals(a, b);
        assertEquals(64, a.length());
        assertNotEquals(a, Authz.policyVersion(false, List.of("a", "b"), ordered, GRANTS));
        assertNotEquals(a, Authz.policyVersion(true, List.of("a"), ordered, GRANTS));
        assertNotEquals(a, Authz.policyVersion(true, List.of("a", "b"), List.of(), GRANTS));
        assertNotEquals(a, Authz.policyVersion(true, List.of("a", "b"), ordered, List.of()));
    }

    /** La misma huella que Go para las mismas entradas ({@code policy-version-go.tsv}). */
    @Test
    void policyVersionMatchesGo() {
        List<String> lines = Golden.text(AuthzTest.class, "policy-version-go.tsv").lines()
                .filter(line -> !line.isBlank()).toList();
        assertFalse(lines.isEmpty());
        for (String line : lines) {
            String[] f = line.split("\t", -1);
            List<String> roles = f[1].isEmpty() ? List.of() : List.of(f[1].split(","));
            List<Permission> permissions =
                    f[2].isEmpty() ? List.of() : List.of(f[2].split(",")).stream().map(Permission::new).toList();
            List<Grant> grants = new ArrayList<>();
            if (!f[3].isEmpty()) {
                for (String g : f[3].split(",")) {
                    String[] p = g.split(":");
                    grants.add(new Grant(UUID.parse(p[0]), AccessLevel.parse(p[1]), Boolean.parseBoolean(p[2])));
                }
            }
            assertEquals(f[4], Authz.policyVersion(Boolean.parseBoolean(f[0]), roles, permissions, grants), line);
        }
    }

    record Row(UUID owner) {
    }

    private static final Field<Row, UUID> OWNER = Fields.comparable("owner_id", Row::owner);

    private static long count(Spec<Row> spec) {
        return List.of(new Row(ORG_A), new Row(ORG_B), new Row(ORG_C)).stream().filter(spec::isSatisfiedBy).count();
    }

    /** {@code TestScopeSpec}. */
    @Test
    void scopeSpec() {
        assertEquals(0, count(Authz.scopeSpec(Context.root(), OWNER, id -> id)));
        Context scoped = Authz.withContext(Context.root(), human(b -> b.requestedOrganizations(List.of(ORG_A))));
        assertEquals(1, count(Authz.scopeSpec(scoped, OWNER, id -> id)));
        assertTrue(Authz.scopeSpec(scoped, OWNER, id -> id).isSatisfiedBy(new Row(ORG_A)));
        Context admin = Authz.withContext(Context.root(), human(b -> b.globalAdmin(true)));
        assertEquals(3, count(Authz.scopeSpec(admin, OWNER, id -> id)));
    }

    @Test
    void principalCompleteness() {
        assertTrue(new Principal(SUBJECT, "ana", Optional.of(PARTY), ActorKind.HUMAN, Map.of()).complete());
        assertFalse(new Principal(SUBJECT, "ana", Optional.empty(), ActorKind.HUMAN, Map.of()).complete());
        assertFalse(new Principal(SUBJECT, "ana", Optional.of(UUID.NIL), ActorKind.HUMAN, Map.of()).complete());
        assertTrue(new Principal(SUBJECT, "svc", Optional.empty(), ActorKind.SERVICE, Map.of()).complete());
        assertFalse(new Principal(UUID.NIL, "svc", Optional.empty(), ActorKind.SERVICE, Map.of()).complete());
        Map<String, String> claims = new HashMap<>(Map.of("iss", "x"));
        Principal p = new Principal(SUBJECT, "ana", Optional.of(PARTY), ActorKind.HUMAN, claims);
        claims.clear();
        assertEquals(Map.of("iss", "x"), p.claims());
        List<String> roles = new ArrayList<>(List.of("r"));
        Subject subject = new Subject(true, false, roles, List.of(CREATE), GRANTS);
        roles.clear();
        assertEquals(List.of("r"), subject.roles());
    }
}
