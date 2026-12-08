package io.github.jhermoso.karpo.fw.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.IndeterminateException;
import io.github.jhermoso.karpo.fw.application.authz.NoCredentialsException;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.InvalidIdentityException;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.UnsupportedException;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.approval.PendingException;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.Fields;
import io.github.jhermoso.karpo.fw.domain.spec.OptionalField;
import io.github.jhermoso.karpo.fw.domain.spec.Specification;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ApplicationTest {

    private static final Context ROOT = Context.root();

    @Test
    void chainPutsTheFirstMiddlewareOutermost() {
        List<String> trace = new ArrayList<>();
        Handler<String, String> core = (ctx, in) -> {
            trace.add("core");
            return in + "!";
        };
        Middleware<String, String> a = next -> (ctx, in) -> {
            trace.add("a>");
            String out = next.handle(ctx, in + "a");
            trace.add("<a");
            return out + "A";
        };
        Middleware<String, String> b = next -> (ctx, in) -> {
            trace.add("b>");
            String out = next.handle(ctx, in + "b");
            trace.add("<b");
            return out + "B";
        };
        assertEquals("xab!BA", Handler.chain(core, a, b).handle(ROOT, "x"));
        assertEquals(List.of("a>", "b>", "core", "<b", "<a"), trace);
        assertSame(core, Handler.chain(core));
    }

    /** {@code TestActorFrom_FallsBackToAuthorization}. */
    @Test
    void actorFromFallsBackToAuthorization() {
        assertSame(Actor.SYSTEM, Contexts.actorFrom(ROOT));
        UUID who = UUID.generate();
        UUID party = UUID.generate();
        Context human = Authz.withContext(ROOT,
                AuthorizationContext.builder("t", who, "boss", ActorKind.HUMAN).actorPartyId(party).build());
        assertEquals(Actor.of(party, "boss"), Contexts.actorFrom(human));
        Context service = Authz.withContext(ROOT,
                AuthorizationContext.builder("t", who, "karpo-host", ActorKind.SERVICE).actorPartyId(who).build());
        assertSame(Actor.SYSTEM, Contexts.actorFrom(service));
        Context system = Authz.withContext(ROOT, AuthorizationContext.builder("t", who, "cron", ActorKind.SYSTEM).build());
        assertSame(Actor.SYSTEM, Contexts.actorFrom(system));
        Actor request = Actor.of(UUID.generate(), "web");
        assertEquals(request, Contexts.actorFrom(Contexts.withActor(human, request)));
    }

    @Test
    void channelIsNormalizedAndUnknownOnesAreIgnored() {
        assertEquals(Optional.empty(), Contexts.channel(ROOT));
        assertEquals(Optional.of(Channel.WEB), Contexts.channel(Contexts.withChannel(ROOT, "  WEB ")));
        assertEquals(Optional.of(Channel.MOBILE), Contexts.channel(Contexts.withChannel(ROOT, "mobile")));
        assertEquals(Optional.of(Channel.DEVICE), Contexts.channel(Contexts.withChannel(ROOT, "Device")));
        assertEquals(Optional.of(Channel.API), Contexts.channel(Contexts.withChannel(ROOT, "api")));
        assertSame(ROOT, Contexts.withChannel(ROOT, "fax"));
        Context web = Contexts.withChannel(ROOT, "web");
        assertEquals(Optional.of(Channel.WEB), Contexts.channel(Contexts.withChannel(web, "")));
        assertEquals(List.of("web", "mobile", "device", "api"), List.of(Channel.values()).stream().map(Channel::text).toList());
        assertEquals(Channel.API, Channel.parse("api"));
        assertEquals("unknown channel: API", assertThrows(IllegalArgumentException.class, () -> Channel.parse("API")).getMessage());
    }

    @Test
    void importProvenanceGetsARunIdWhenItHasNone() {
        assertEquals(Optional.empty(), Contexts.importProvenance(ROOT));
        ImportProvenance given = new ImportProvenance("legacy", UUID.generate(), Optional.of("f.csv"));
        assertEquals(Optional.of(given), Contexts.importProvenance(Contexts.withImportProvenance(ROOT, given)));
        ImportProvenance stored = Contexts.importProvenance(
                Contexts.withImportProvenance(ROOT, new ImportProvenance("legacy", UUID.NIL, Optional.of("f.csv")))).orElseThrow();
        assertFalse(stored.runId().isZero());
        assertEquals("legacy", stored.sourceKey());
        assertEquals(Optional.of("f.csv"), stored.sourceFile());
    }

    @Test
    void correlationAndCausationAreSetAndRemoved() {
        assertEquals(Optional.empty(), Contexts.correlationId(ROOT));
        assertEquals(Optional.empty(), Contexts.causationId(ROOT));
        Context ctx = Contexts.withCausationId(Contexts.withCorrelationId(ROOT, "c-1"), "e-1");
        assertEquals(Optional.of("c-1"), Contexts.correlationId(ctx));
        assertEquals(Optional.of("e-1"), Contexts.causationId(ctx));
        assertEquals(Optional.empty(), Contexts.correlationId(Contexts.withCorrelationId(ctx, "")));
        assertEquals(Optional.of("e-1"), Contexts.causationId(Contexts.withCorrelationId(ctx, "")));
        assertEquals(Optional.empty(), Contexts.causationId(Contexts.withCausationId(ctx, "")));
        assertEquals(Optional.empty(), Contexts.correlationId(Contexts.withCorrelationId(ctx, Optional.empty())));
        assertEquals(Optional.empty(), Contexts.causationId(Contexts.withCausationId(ctx, Optional.empty())));
        assertEquals(Optional.of("c-2"), Contexts.correlationId(Contexts.withCorrelationId(ctx, Optional.of("c-2"))));
        assertEquals(Optional.of("e-2"), Contexts.causationId(Contexts.withCausationId(ctx, Optional.of("e-2"))));
        assertThrows(NullPointerException.class, () -> Contexts.withCorrelationId(ROOT, (String) null));
    }

    @Test
    void outcomesLookOnlyAtTheOuterType() {
        assertEquals("ok", Outcomes.OK);
        assertEquals("validation", Outcomes.of(new ValidationException("x")));
        assertEquals("validation", Outcomes.of(new InvalidIdentityException("x")));
        assertEquals("rule", Outcomes.of(new RuleViolationException("x")));
        assertEquals("not_found", Outcomes.of(new NotFoundException("x")));
        assertEquals("conflict", Outcomes.of(new ConflictException("x")));
        assertEquals("conflict", Outcomes.of(new PendingException()));
        assertEquals("unauthorized", Outcomes.of(new UnauthorizedException("x")));
        assertEquals("unauthorized", Outcomes.of(new NoCredentialsException()));
        assertEquals("forbidden", Outcomes.of(new ForbiddenException("x")));
        assertEquals("error", Outcomes.of(new UnsupportedException("x")));
        assertEquals("error", Outcomes.of(new IndeterminateException("down")));
        assertEquals("error", Outcomes.of(new IllegalStateException("x")));
        assertEquals("error", Outcomes.of(new IllegalStateException(new ValidationException("wrapped"))));
        assertThrows(NullPointerException.class, () -> Outcomes.of(null));
    }

    @Test
    void mapperMapsEveryElementInOrder() {
        List<Integer> lengths = Mapper.mapAll(List.of("a", "bbb", "cc"), String::length);
        assertEquals(List.of(1, 3, 2), lengths);
        assertThrows(UnsupportedOperationException.class, () -> lengths.add(1));
        assertEquals(List.of(), Mapper.mapAll(List.<String>of(), String::length));
    }

    @Test
    void schemaExceptionsCarryTheSentinelAndTheDetail() {
        assertEquals("schema outdated", new SchemaOutdatedException().getMessage());
        assertEquals("schema outdated: sales needs 3 migrations", new SchemaOutdatedException("sales needs 3 migrations").getMessage());
        assertEquals("schema dirty", new SchemaDirtyException().getMessage());
        assertEquals("schema dirty: sales v4", new SchemaDirtyException("sales v4").getMessage());
        assertThrows(NullPointerException.class, () -> new SchemaOutdatedException(null));
        assertThrows(NullPointerException.class, () -> new SchemaDirtyException(null));
        assertEquals("*", Dispatcher.WILDCARD_EVENT_TYPE);
    }

    record Row(UUID owner, Optional<UUID> merged) {
    }

    private static final Field<Row, UUID> OWNER = Fields.comparable("owner_id", Row::owner);
    private static final OptionalField<Row, UUID> MERGED = Fields.optional("merged_id", Row::merged);

    @Test
    void mergedPartiesAreLeftOut() {
        UUID a = UUID.generate();
        UUID b = UUID.generate();
        Optional<MergedParties> source = Optional.of(ctx -> List.of(a.toString()));
        assertEquals(List.of(a), Merged.ids(ROOT, source, false, id -> id));
        assertEquals(List.of(), Merged.ids(ROOT, source, true, id -> id));
        assertEquals(List.of(), Merged.ids(ROOT, Optional.empty(), false, id -> id));
        assertEquals(List.of(a.toString()), Merged.ids(ROOT, source, false, UUID::toString));

        List<Specification<Row>> without = Merged.without(ROOT, source, false, OWNER, id -> id);
        assertEquals(1, without.size());
        assertFalse(without.get(0).isSatisfiedBy(new Row(a, Optional.empty())));
        assertTrue(without.get(0).isSatisfiedBy(new Row(b, Optional.empty())));
        assertEquals(List.of(), Merged.without(ROOT, source, true, OWNER, id -> id));
        assertEquals(List.of(), Merged.without(ROOT, Optional.of(ctx -> List.of()), false, OWNER, id -> id));

        List<Specification<Row>> optional = Merged.withoutOptional(ROOT, source, false, MERGED, id -> id);
        assertEquals(1, optional.size());
        assertTrue(optional.get(0).isSatisfiedBy(new Row(b, Optional.empty())));
        assertTrue(optional.get(0).isSatisfiedBy(new Row(b, Optional.of(b))));
        assertFalse(optional.get(0).isSatisfiedBy(new Row(b, Optional.of(a))));
        assertEquals(List.of(), Merged.withoutOptional(ROOT, source, true, MERGED, id -> id));
        assertEquals(List.of(), Merged.withoutOptional(ROOT, Optional.empty(), false, MERGED, id -> id));

        Optional<MergedParties> broken = Optional.of(ctx -> List.of("not-a-uuid"));
        assertThrows(InvalidIdentityException.class, () -> Merged.ids(ROOT, broken, false, id -> id));
        Optional<MergedParties> failing = Optional.of(ctx -> {
            throw new IllegalStateException("db down");
        });
        assertThrows(IllegalStateException.class, () -> Merged.without(ROOT, failing, false, OWNER, id -> id));
    }

    @Test
    void companyTodayFallsBackToUtcAndTheDomainClock() {
        UUID company = UUID.generate();
        Instant lateUtc = Instant.parse("2026-01-01T23:30:00Z");
        assertEquals(Date.of(2026, 1, 1), CompanyToday.dateOf(ROOT, Optional.empty(), company, lateUtc));
        List<Object> seen = new ArrayList<>();
        Optional<CompanyToday> madrid = Optional.of((ctx, c, at) -> {
            seen.add(c);
            seen.add(at);
            return Date.of(2026, 1, 2);
        });
        assertEquals(Date.of(2026, 1, 2), CompanyToday.dateOf(ROOT, madrid, company, lateUtc));
        assertEquals(List.of(company, lateUtc), seen);
        try (DomainClock.Restore _ = DomainClock.set(() -> Instant.parse("2030-06-15T12:00:00Z"))) {
            assertEquals(Date.of(2030, 6, 15), CompanyToday.todayOf(ROOT, Optional.empty(), company));
            assertEquals(Date.of(2030, 6, 15), CompanyToday.orToday(ROOT, Optional.empty(), company, Optional.empty()));
            assertEquals(Date.of(2026, 1, 2), CompanyToday.todayOf(ROOT, madrid, company));
            assertEquals(Instant.parse("2030-06-15T12:00:00Z"), seen.get(seen.size() - 1));
        }
        assertEquals(Date.of(2001, 2, 3), CompanyToday.orToday(ROOT, madrid, company, Optional.of(Date.of(2001, 2, 3))));
        assertNotEquals(Date.of(2001, 2, 3), CompanyToday.orToday(ROOT, madrid, company, Optional.empty()));
    }
}
