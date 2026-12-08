package io.github.jhermoso.karpo.fw.application.authorization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.authz.AccessLevel;
import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.Authenticator;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Grant;
import io.github.jhermoso.karpo.fw.application.authz.InvalidCredentialsException;
import io.github.jhermoso.karpo.fw.application.authz.NoCredentialsException;
import io.github.jhermoso.karpo.fw.application.authz.Outcome;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.application.authz.Principal;
import io.github.jhermoso.karpo.fw.application.authz.Request;
import io.github.jhermoso.karpo.fw.application.authz.Resolution;
import io.github.jhermoso.karpo.fw.application.authz.ServicePrincipal;
import io.github.jhermoso.karpo.fw.application.authz.Subject;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DirectoryResolverTest {

    private static final Context CTX = Context.root();
    private static final Request PLAIN = new Request("", Optional.empty(), Optional.empty());
    private static final Request CORRELATED = new Request("", Optional.empty(), Optional.of("c-1"));

    private static Principal user(UUID id) {
        return new Principal(id, "u", Optional.of(UUID.generate()), ActorKind.HUMAN, Map.of());
    }

    private static Principal service(UUID id, String name) {
        return new Principal(id, name, Optional.empty(), ActorKind.SERVICE, Map.of());
    }

    private static Subject subject(boolean active, boolean locked, List<String> roles, List<Permission> permissions,
            List<Grant> grants) {
        return new Subject(active, locked, roles, permissions, grants);
    }

    private record Case(String name, Principal principal, Outcome outcome, Optional<String> reason) {
    }

    /** {@code TestResolver}. */
    @Test
    void resolver() {
        MemoryDirectory dir = new MemoryDirectory();
        UUID org = UUID.generate();
        UUID ana = UUID.generate();
        UUID admin = UUID.generate();
        UUID inactive = UUID.generate();
        UUID locked = UUID.generate();
        UUID svc = UUID.generate();
        UUID named = UUID.generate();
        Permission create = new Permission("Parties.Party.Create");
        Permission invoices = new Permission("Billing.Invoice.Read");
        List<Grant> grants = List.of(new Grant(org, AccessLevel.FULL, false));
        dir.put(ana, subject(true, false, List.of("clerk"), List.of(create), grants));
        dir.put(admin, subject(true, false, List.of(), List.of(Permission.WILDCARD), List.of()));
        dir.put(named, subject(true, false, List.of("GlobalSuperAdmin"), List.of(), List.of()));
        dir.put(inactive, subject(false, false, List.of(), List.of(), List.of()));
        dir.put(locked, subject(true, true, List.of(), List.of(), List.of()));
        DirectoryResolver r = new DirectoryResolver(dir, new DirectoryResolver.Options("",
                List.of(new ServicePrincipal(svc, "billing", List.of(Permission.WILDCARD, invoices)))));

        List<Case> cases = List.of(
                new Case("incomplete", new Principal(ana, "ana", Optional.empty(), ActorKind.HUMAN, Map.of()),
                        Outcome.DENY, Optional.of(Resolution.REASON_INCOMPLETE_PRINCIPAL)),
                new Case("unknown", user(UUID.generate()), Outcome.DENY,
                        Optional.of(Resolution.REASON_UNKNOWN_SUBJECT)),
                new Case("inactive", user(inactive), Outcome.DENY, Optional.of(Resolution.REASON_INACTIVE_USER)),
                new Case("locked", user(locked), Outcome.DENY, Optional.of(Resolution.REASON_LOCKED_USER)),
                new Case("unknown service", service(UUID.generate(), "x"), Outcome.DENY,
                        Optional.of(Resolution.REASON_UNKNOWN_SERVICE)),
                new Case("user", user(ana), Outcome.ALLOW, Optional.empty()),
                new Case("admin", user(admin), Outcome.ALLOW, Optional.empty()),
                new Case("service", service(svc, "billing"), Outcome.ALLOW, Optional.empty()));
        for (Case c : cases) {
            Resolution res = r.resolve(CTX, c.principal(), CORRELATED);
            assertEquals(c.outcome(), res.outcome(), c.name());
            assertEquals(c.reason(), res.reason(), c.name());
        }

        Principal anaPrincipal = user(ana);
        AuthorizationContext c =
                r.resolve(CTX, anaPrincipal, new Request("", Optional.of(List.of(org)), Optional.of("c-1"))).context()
                        .orElseThrow();
        assertFalse(c.isGlobalAdmin());
        assertTrue(c.canWrite(org));
        assertEquals(Optional.of("c-1"), c.correlationId());
        assertEquals("erp-security", c.tenantId());
        assertEquals(Authz.policyVersion(true, List.of("clerk"), List.of(create), grants), c.policyVersion());
        assertEquals(ActorKind.HUMAN, c.actorKind());
        assertEquals(anaPrincipal.partyId(), c.actorPartyId());
        assertEquals("u", c.subjectName());
        assertEquals(ana, c.subjectId());
        assertEquals(grants, c.grants());
        assertEquals(List.of(create), c.permissions());
        assertEquals(List.of(org), c.requestedOrganizationIds());
        assertEquals(Optional.empty(), r.resolve(CTX, anaPrincipal, PLAIN).context().orElseThrow().correlationId());
        assertTrue(r.resolve(CTX, user(admin), PLAIN).context().orElseThrow().isGlobalAdmin());
        // El nombre de un rol no hace administrador global: sólo el comodín.
        assertFalse(r.resolve(CTX, user(named), PLAIN).context().orElseThrow().isGlobalAdmin());
        assertEquals(Optional.empty(), r.resolve(CTX, user(inactive), PLAIN).context());

        AuthorizationContext s = r.resolve(CTX, service(svc, "billing"), CORRELATED).context().orElseThrow();
        assertFalse(s.hasPermission(create));
        assertTrue(s.hasPermission(invoices));
        assertEquals("erp-security", s.tenantId());
        assertEquals(Optional.of("c-1"), s.correlationId());

        dir.failWith(new IllegalStateException("db down"));
        Resolution failed = r.resolve(CTX, user(ana), PLAIN);
        assertEquals(Outcome.INDETERMINATE, failed.outcome());
        assertEquals(Optional.of("repository-failure"), failed.reason());
        dir.recover();
        assertEquals(Outcome.ALLOW, r.resolve(CTX, user(ana), PLAIN).outcome());
    }

    @Test
    void optionsChooseTheTenant() {
        assertEquals("acme", new DirectoryResolver.Options("acme", List.of()).tenantId());
        UUID svc = UUID.generate();
        DirectoryResolver r = new DirectoryResolver(new MemoryDirectory(),
                new DirectoryResolver.Options("acme", List.of(new ServicePrincipal(UUID.generate(), "other", List.of()),
                        new ServicePrincipal(svc, "declared", List.of()))));
        AuthorizationContext c = r.resolve(CTX, service(svc, "token-name"), PLAIN).context().orElseThrow();
        assertEquals("acme", c.tenantId());
        assertEquals(svc, c.subjectId());
        assertEquals("declared", c.subjectName());
        // Declarado sin nombre, toma el del principal; con un nombre en blanco no hay contexto válido.
        UUID unnamed = UUID.generate();
        UUID blank = UUID.generate();
        DirectoryResolver loose = new DirectoryResolver(new MemoryDirectory(), new DirectoryResolver.Options("acme",
                List.of(new ServicePrincipal(unnamed, "", List.of()), new ServicePrincipal(blank, " ", List.of()))));
        assertEquals("token-name",
                loose.resolve(CTX, service(unnamed, "token-name"), PLAIN).context().orElseThrow().subjectName());
        Resolution invalid = loose.resolve(CTX, service(blank, "token-name"), PLAIN);
        assertEquals(Outcome.INDETERMINATE, invalid.outcome());
        assertEquals(Optional.of("invalid-service-principal"), invalid.reason());
        DirectoryResolver defaults = new DirectoryResolver(new MemoryDirectory(), DirectoryResolver.Options.DEFAULTS);
        assertEquals(Optional.of(Resolution.REASON_UNKNOWN_SERVICE),
                defaults.resolve(CTX, service(svc, "x"), PLAIN).reason());
    }

    @Test
    void memoryDirectory() {
        MemoryDirectory dir = new MemoryDirectory();
        UUID id = UUID.generate();
        assertEquals(Optional.empty(), dir.subject(CTX, id));
        Subject s = subject(true, false, List.of(), List.of(), List.of());
        dir.put(id, s);
        assertEquals(Optional.of(s), dir.subject(CTX, id));
        IllegalStateException down = new IllegalStateException("db down");
        dir.failWith(down);
        assertSame(down, assertThrows(IllegalStateException.class, () -> dir.subject(CTX, id)));
        dir.recover();
        assertEquals(Optional.of(s), dir.subject(CTX, id));
    }

    @Test
    void memoryDirectoryIsSafeAcrossThreads() {
        MemoryDirectory dir = new MemoryDirectory();
        UUID[] ids = new UUID[16];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = UUID.generate();
        }
        dir.failWith(new IllegalStateException("down"));
        dir.recover(); // si no soltara el cerrojo, los demás hilos no terminarían
        Threads.race(16, i -> {
            for (int j = 0; j < 200; j++) {
                dir.put(ids[i], subject(true, false, List.of("r" + j), List.of(), List.of()));
                assertTrue(dir.subject(CTX, ids[(i + 1) % ids.length]).map(Subject::active).orElse(true));
            }
        });
        for (UUID id : ids) {
            assertEquals(List.of("r199"), dir.subject(CTX, id).orElseThrow().roles());
        }
    }

    private static Authenticator fixed(String name, RuntimeException failure) {
        return (ctx, credentials) -> {
            if (credentials.isEmpty()) {
                throw new NoCredentialsException();
            }
            if (failure != null) {
                throw failure;
            }
            return new Principal(UUID.generate(), name, Optional.empty(), ActorKind.SERVICE, Map.of());
        };
    }

    /** {@code TestAuthenticators_FirstThatRecognizesTheCredentialsWins}. */
    @Test
    void firstAuthenticatorThatRecognizesTheCredentialsWins() {
        Authenticator own = fixed("own", new InvalidCredentialsException());
        Authenticator external = fixed("external", null);
        assertEquals("external", Authenticators.of(own, external).authenticate(CTX, "token").name());
        assertThrows(NoCredentialsException.class, () -> Authenticators.of(own, external).authenticate(CTX, ""));
        assertThrows(InvalidCredentialsException.class, () -> Authenticators.of(own, own).authenticate(CTX, "token"));
        // Una caída no impide que otro autentique; si nadie lo hace, se lanza la primera.
        IllegalStateException down = new IllegalStateException("identity source unavailable");
        IllegalStateException alsoDown = new IllegalStateException("second outage");
        assertEquals("external", Authenticators.of(fixed("x", down), external).authenticate(CTX, "token").name());
        assertSame(down, assertThrows(IllegalStateException.class,
                () -> Authenticators.of(fixed("x", down), own, fixed("y", alsoDown)).authenticate(CTX, "token")));
        assertThrows(NoCredentialsException.class, () -> Authenticators.of().authenticate(CTX, "token"));
    }
}
