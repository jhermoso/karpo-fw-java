package io.github.jhermoso.karpo.fw.application.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.Handler;
import io.github.jhermoso.karpo.fw.application.IdempotencyKeyed;
import io.github.jhermoso.karpo.fw.application.Middleware;
import io.github.jhermoso.karpo.fw.application.Validatable;
import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.json.JsonCodecException;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.testing.AppFixture;
import io.github.jhermoso.karpo.fw.testing.MemoryIdempotencyStore;
import io.github.jhermoso.karpo.fw.testing.Widget;
import io.github.jhermoso.karpo.fw.testing.WidgetId;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class PipelineTest {

    public record RenameWidget(Optional<WidgetId> id, String name, Optional<String> key)
            implements Validatable, IdempotencyKeyed {

        @Override
        public void validate() {
            Validation v = new Validation();
            v.require(id.isPresent(), "id", "required", "id is required");
            v.require(!name.isEmpty(), "name", "required", "name is required");
            v.throwIfInvalid();
        }

        @Override
        public Optional<String> idempotencyKey() {
            return key;
        }
    }

    public record OpenWidget(String name, Optional<String> key) implements IdempotencyKeyed {
        @Override
        public Optional<String> idempotencyKey() {
            return key;
        }
    }

    private static <I, O> Middleware<I, O> tracer(List<String> trace, String name) {
        return next -> (ctx, in) -> {
            trace.add(name + ">");
            try {
                return next.handle(ctx, in);
            } finally {
                trace.add("<" + name);
            }
        };
    }

    @Test
    void chainOrderValidationTransactionAndIdempotency() {
        try (AppFixture f = new AppFixture()) {
            Widget w = f.create("Alpha");
            List<String> trace = new ArrayList<>();
            AtomicInteger calls = new AtomicInteger();
            Handler<RenameWidget, String> core = (ctx, c) -> {
                calls.incrementAndGet();
                return f.orch.update(ctx, c.id().orElseThrow(), (x, wd) -> wd.rename(c.name())).name();
            };
            Handler<RenameWidget, String> h = Handler.chain(core,
                    tracer(trace, "outer"),
                    Pipeline.idempotent(String.class, new MemoryIdempotencyStore(), Duration.ofHours(1)),
                    Pipeline.validating(),
                    Pipeline.retryOnConflict(3, Duration.ofMillis(1)),
                    Pipeline.transactional(f.h.store),
                    tracer(trace, "inner"));
            RenameWidget invalid = new RenameWidget(Optional.empty(), "", Optional.empty());
            assertThrows(ValidationException.class, () -> h.handle(Context.root(), invalid));
            assertEquals(0, calls.get(), "invalid command must not reach the handler");
            RenameWidget ok = new RenameWidget(Optional.of(w.id()), "Beta", Optional.of("k1"));
            assertEquals("Beta", h.handle(Context.root(), ok));
            assertEquals("Beta", h.handle(Context.root(), ok));
            assertEquals(1, calls.get(), "idempotent replay must not execute");
            assertEquals(List.of("outer>", "<outer", "outer>", "inner>", "<inner", "<outer", "outer>", "<outer"), trace);
        }
    }

    @Test
    void retryOnConflict() {
        AtomicInteger attempts = new AtomicInteger();
        Handler<Integer, Integer> h = Handler.chain((ctx, in) -> {
            if (attempts.incrementAndGet() < 3) {
                throw new ConflictException("x", UUID.generate(), 1, "stale version");
            }
            return 7;
        }, Pipeline.retryOnConflict(3, Duration.ZERO));
        assertEquals(7, h.handle(Context.root(), 0));
        assertEquals(3, attempts.get());
    }

    @Test
    void retryOnConflictGivesUpAndOnlyRetriesConflicts() {
        AtomicInteger attempts = new AtomicInteger();
        ConflictException last = new ConflictException("stale");
        Handler<Integer, Integer> always = Handler.chain((ctx, in) -> {
            attempts.incrementAndGet();
            throw last;
        }, Pipeline.retryOnConflict(0, Duration.ZERO));
        assertSame(last, assertThrows(ConflictException.class, () -> always.handle(Context.root(), 0)));
        assertEquals(1, attempts.get(), "attempts < 1 is one attempt");
        attempts.set(0);
        Handler<Integer, Integer> notFound = Handler.chain((ctx, in) -> {
            attempts.incrementAndGet();
            throw new NotFoundException("x");
        }, Pipeline.retryOnConflict(5, Duration.ZERO));
        assertThrows(NotFoundException.class, () -> notFound.handle(Context.root(), 0));
        assertEquals(1, attempts.get());
    }

    @Test
    @Timeout(10)
    void retryOnConflictStopsWhenTheContextEnds() {
        Handler<Integer, Integer> h = Handler.chain((ctx, in) -> {
            throw new ConflictException("stale");
        }, Pipeline.retryOnConflict(5, Duration.ofHours(1)));
        try (Context.Cancelable c = Context.root().withCancel()) {
            c.cancel();
            assertThrows(io.github.jhermoso.karpo.fw.domain.CanceledException.class, () -> h.handle(c.context(), 0));
        }
        Thread.currentThread().interrupt();
        assertThrows(IllegalStateException.class, () -> h.handle(Context.root(), 0));
        assertEquals(true, Thread.interrupted());
    }

    private static Context caller(String name) {
        return Authz.withContext(Context.root(),
                AuthorizationContext.builder("t1", UUID.generate(), name, ActorKind.HUMAN).actorPartyId(UUID.generate()).build());
    }

    @Test
    void idempotentKeyBelongsToTheCallerAndToTheRequest() {
        AtomicInteger calls = new AtomicInteger();
        Handler<OpenWidget, String> h = Handler.chain((ctx, c) -> {
            calls.incrementAndGet();
            return Authz.fromContext(ctx).orElseThrow().subjectName() + " opened " + c.name();
        }, Pipeline.idempotent(String.class, new MemoryIdempotencyStore(), Duration.ofHours(1)));
        Context ana = caller("ana");
        Context luis = caller("luis");
        String first = h.handle(ana, new OpenWidget("Alpha", Optional.of("k1")));
        assertEquals("ana opened Alpha", first);
        assertEquals(first, h.handle(ana, new OpenWidget("Alpha", Optional.of("k1"))));
        assertEquals(1, calls.get());
        assertEquals("luis opened Alpha", h.handle(luis, new OpenWidget("Alpha", Optional.of("k1"))));
        assertEquals(2, calls.get());
        RuleViolationException rv = assertThrows(RuleViolationException.class,
                () -> h.handle(ana, new OpenWidget("Beta", Optional.of("k1"))));
        assertEquals(Optional.of(Pipeline.CODE_IDEMPOTENCY_KEY_REUSED), rv.code());
        assertEquals(2, calls.get());
        // Sin clave, o con la clave vacía, pasa siempre.
        h.handle(ana, new OpenWidget("Alpha", Optional.empty()));
        h.handle(ana, new OpenWidget("Alpha", Optional.of("")));
        assertEquals(4, calls.get());
    }

    @Test
    void idempotentNegatives() {
        assertThrows(JsonCodecException.class,
                () -> Pipeline.idempotent(java.time.Duration.class, new MemoryIdempotencyStore(), Duration.ZERO));
        MemoryIdempotencyStore store = new MemoryIdempotencyStore();
        Handler<OpenWidget, String> h = Handler.chain((ctx, c) -> "x",
                Pipeline.idempotent(String.class, store, Duration.ZERO));
        OpenWidget req = new OpenWidget("A", Optional.of("k"));
        String key = OpenWidget.class.getName() + ":\"System\":k";
        store.put(Context.root(), key, RawJson.of("{\"unexpected\":true}"), Duration.ZERO);
        assertThrows(JsonCodecException.class, () -> h.handle(Context.root(), req));
    }

    @Test
    void callerFallsBackToTheActor() {
        assertEquals("System", Pipeline.caller(Context.root()));
        UUID party = UUID.generate();
        assertEquals(party.toString(), Pipeline.caller(Contexts.withActor(Context.root(), Actor.of(party, "Ana"))));
    }

    @Test
    void requirePermission() {
        assertThrows(IllegalArgumentException.class, () -> Pipeline.requirePermission(new Permission("bad")));
        Handler<Integer, Integer> h = Handler.chain((ctx, in) -> in + 1,
                Pipeline.requirePermission(new Permission("Parties.Party.Read")));
        assertThrows(UnauthorizedException.class, () -> h.handle(Context.root(), 1));
        assertThrows(ForbiddenException.class, () -> h.handle(caller("ana"), 1));
        Context allowed = Authz.withContext(Context.root(), AuthorizationContext.builder("t1", UUID.generate(), "ana",
                ActorKind.HUMAN).actorPartyId(UUID.generate()).permissions(List.of(new Permission("Parties.Party.Read"))).build());
        assertEquals(2, h.handle(allowed, 1));
    }

    @Test
    void validatingConvertsOtherDomainExceptions() {
        record Bad() implements Validatable {
            @Override
            public void validate() {
                throw new RuleViolationException("x", "not valid at all");
            }
        }
        record Bug() implements Validatable {
            @Override
            public void validate() {
                throw new IllegalStateException("bug");
            }
        }
        Handler<Object, Object> h = Handler.chain((ctx, in) -> in, Pipeline.validating());
        ValidationException e = assertThrows(ValidationException.class, () -> h.handle(Context.root(), new Bad()));
        assertEquals(1, e.errors().size());
        assertEquals("", e.errors().getFirst().field());
        assertEquals("invalid", e.errors().getFirst().code());
        assertThrows(IllegalStateException.class, () -> h.handle(Context.root(), new Bug()));
        assertEquals("plain", h.handle(Context.root(), "plain"));
    }
}
