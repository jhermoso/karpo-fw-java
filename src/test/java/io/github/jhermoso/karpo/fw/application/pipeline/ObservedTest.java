package io.github.jhermoso.karpo.fw.application.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Handler;
import io.github.jhermoso.karpo.fw.application.authz.IndeterminateException;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.InvalidIdentityException;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.log.vanilla.VanillaLogger;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.metrics.vanilla.Registry;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.SpanContext;
import io.github.jhermoso.karpo.fw.trace.StartConfig;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import io.github.jhermoso.karpo.fw.trace.vanilla.FinishedSpan;
import io.github.jhermoso.karpo.fw.trace.vanilla.Recorder;
import io.github.jhermoso.karpo.fw.trace.vanilla.VanillaTracer;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ObservedTest {

    public record RenameParty(String name) {
    }

    private static final String TYPE = RenameParty.class.getName();

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of(Optional.empty(), "ok"),
                Arguments.of(Optional.of(new ValidationException(List.of(new FieldError("name", "required", "")))), "validation"),
                Arguments.of(Optional.of(new InvalidIdentityException("bad id")), "validation"),
                Arguments.of(Optional.of(new RuleViolationException("parties.closed", "closed")), "rule"),
                Arguments.of(Optional.of(new NotFoundException("party")), "not_found"),
                Arguments.of(Optional.of(new ConflictException("version")), "conflict"),
                Arguments.of(Optional.of(new UnauthorizedException()), "unauthorized"),
                Arguments.of(Optional.of(new ForbiddenException()), "forbidden"),
                Arguments.of(Optional.of(new IndeterminateException()), "error"),
                Arguments.of(Optional.of(new IllegalStateException("sqlrepo: connection refused")), "error"));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void outcomeFollowsTheTaxonomy(Optional<RuntimeException> fail, String outcome) {
        StringBuilder logs = new StringBuilder();
        Recorder rec = new Recorder(0);
        Registry reg = new Registry();
        Handler<RenameParty, String> h = Handler.chain((ctx, in) -> {
            if (fail.isPresent()) {
                throw fail.get();
            }
            return in.name();
        }, Pipeline.observed(RenameParty.class, VanillaLogger.json(logs, Level.INFO),
                new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(rec)), reg));
        Context ctx = Contexts.withCorrelationId(Context.root(), "flow-7");
        if (fail.isPresent()) {
            assertSame(fail.get(), assertThrows(RuntimeException.class, () -> h.handle(ctx, new RenameParty("Ada Lovelace"))));
        } else {
            h.handle(ctx, new RenameParty("Ada Lovelace"));
        }
        assertEquals(1, reg.histogramCount(Metrics.USE_CASE_DURATION, "request", TYPE, "outcome", outcome));
        List<FinishedSpan> spans = rec.spans();
        assertEquals(1, spans.size());
        assertEquals(TYPE, spans.getFirst().name());
        assertEquals(Optional.of(outcome), spans.getFirst().attr("outcome"));
        assertEquals(outcome.equals("error"), spans.getFirst().error().isPresent());
        assertFalse(logs.toString().contains("Ada") || spans.getFirst().attributes().toString().contains("Ada"));
        if (!outcome.equals("error")) {
            assertEquals("", logs.toString());
            return;
        }
        String line = logs.toString().strip();
        assertEquals("\"ERROR\"", JsonTrees.at(line, "level"));
        assertEquals("\"" + TYPE + "\"", JsonTrees.at(line, "request"));
        assertEquals("\"flow-7\"", JsonTrees.at(line, "correlation_id"));
        assertEquals("\"" + spans.getFirst().context().traceId() + "\"", JsonTrees.at(line, "trace_id"));
        assertTrue(JsonTrees.at(line, "error").contains(fail.get().getMessage() == null ? "" : fail.get().getMessage()));
    }

    @Test
    void rejectionsAreLoggedAtDebug() {
        StringBuilder logs = new StringBuilder();
        Handler<RenameParty, String> h = Handler.chain((ctx, in) -> {
            throw new NotFoundException("party");
        }, Pipeline.observed(RenameParty.class, VanillaLogger.json(logs, Level.DEBUG), Tracer.noop(), Meter.noop()));
        assertThrows(NotFoundException.class, () -> h.handle(Context.root(), new RenameParty("x")));
        assertEquals("\"use case rejected\"", JsonTrees.at(logs.toString().strip(), "msg"));
    }

    @Test
    void spanIsAChildOfTheCallerSpan() {
        Recorder rec = new Recorder(0);
        VanillaTracer tracer = new VanillaTracer(VanillaTracer.Options.DEFAULTS.withExporter(rec));
        AtomicReference<SpanContext> inside = new AtomicReference<>();
        Handler<RenameParty, String> h = Handler.chain((ctx, in) -> {
            inside.set(Traces.fromContext(ctx).spanContext());
            return "";
        }, Pipeline.observed(RenameParty.class, Log.discard(), tracer, Meter.noop()));
        Tracer.Started server = tracer.start(Context.root(), "GET /parties/{id}", StartConfig.DEFAULTS.withKind(Kind.SERVER));
        h.handle(server.context(), new RenameParty(""));
        server.span().end();
        FinishedSpan useCase = rec.named(TYPE).getFirst();
        assertEquals(Optional.of(server.span().spanContext().spanId()), useCase.parentId());
        assertEquals(server.span().spanContext().traceId(), useCase.context().traceId());
        assertEquals(useCase.context(), inside.get());
    }

    @Test
    void withoutDestinationsDoesNothing() {
        Handler<RenameParty, String> h = Handler.chain((ctx, in) -> in.name(),
                Pipeline.observed(RenameParty.class, Log.discard(), Tracer.noop(), Meter.noop()));
        assertEquals("x", h.handle(Context.root(), new RenameParty("x")));
    }
}
