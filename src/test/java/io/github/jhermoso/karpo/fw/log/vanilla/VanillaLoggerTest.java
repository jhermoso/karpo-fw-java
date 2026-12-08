package io.github.jhermoso.karpo.fw.log.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import io.github.jhermoso.karpo.fw.trace.vanilla.VanillaTracer;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class VanillaLoggerTest {

    /** Un manejador que guarda los registros. */
    private static final class Capture implements Handler {
        final List<Record> records = new ArrayList<>();
        final Level min;

        Capture(Level min) {
            this.min = min;
        }

        @Override
        public boolean enabled(Level level) {
            return level.compareTo(min) >= 0;
        }

        @Override
        public void handle(Record record) {
            records.add(record);
        }

        Record only() {
            assertEquals(1, records.size());
            return records.get(0);
        }
    }

    /** Lo que sigue a la hora en una línea JSON (la hora es la del reloj). */
    private static String afterTime(StringBuilder out) {
        String line = out.toString();
        assertTrue(line.startsWith("{\"time\":\"") && line.endsWith("}\n"), line);
        return line.substring(line.indexOf("\",\"level\"") + 2, line.length() - 1);
    }

    /** {@code TestVanillaLogger_JSON}. */
    @Test
    void json() {
        StringBuilder out = new StringBuilder();
        VanillaLogger.json(out, Level.DEBUG).info("user logged in", "user_id", "usr_123", "role", "admin");
        assertEquals("\"level\":\"INFO\",\"msg\":\"user logged in\",\"user_id\":\"usr_123\",\"role\":\"admin\"}",
                afterTime(out));
    }

    /** {@code TestVanillaLogger_With}. */
    @Test
    void with() {
        StringBuilder out = new StringBuilder();
        VanillaLogger base = VanillaLogger.json(out, Level.INFO);
        Logger scoped = base.with("service", "parties", "tenant", "ten_001");
        assertNotSame(base, scoped);
        scoped.warn("rate limit nearing threshold", "current", 85);
        assertEquals("\"level\":\"WARN\",\"msg\":\"rate limit nearing threshold\",\"service\":\"parties\","
                + "\"tenant\":\"ten_001\",\"current\":85}", afterTime(out));
        // El de partida no cambia, y los atributos se acumulan en orden.
        Capture capture = new Capture(Level.DEBUG);
        VanillaLogger root = VanillaLogger.of(capture);
        Logger nested = root.with("a", 1).with("b", 2);
        root.info("plain");
        nested.info("nested", "c", 3);
        assertEquals(List.of(), capture.records.get(0).attrs());
        assertEquals(List.of(new Attr("a", 1), new Attr("b", 2), new Attr("c", 3)), capture.records.get(1).attrs());
    }

    /** {@code TestVanillaLogger_ReadsTheContext}. */
    @Test
    void readsTheContext() {
        StringBuilder out = new StringBuilder();
        UUID actorId = UUID.generate();
        Context ctx = Contexts.withCorrelationId(Context.root(), "corr-1");
        ctx = Contexts.withCausationId(ctx, "msg-9");
        ctx = Contexts.withActor(ctx, Actor.of(actorId, "Ada Lovelace"));
        Tracer.Started started = new VanillaTracer().start(ctx, "test");
        Span span = started.span();

        VanillaLogger.json(out, Level.INFO).withContext(started.context()).info("order created", "order", 7);
        span.end();

        assertEquals("\"level\":\"INFO\",\"msg\":\"order created\",\"order\":7,\"correlation_id\":\"corr-1\","
                + "\"causation_id\":\"msg-9\",\"trace_id\":\"" + span.spanContext().traceId() + "\",\"span_id\":\""
                + span.spanContext().spanId() + "\",\"actor\":\"" + actorId + "\"}", afterTime(out));
        assertFalse(out.toString().contains("Ada"), "the actor name is personal data and must not be logged");
    }

    /** {@code TestVanillaLogger_WithoutContextAddsNothing}. */
    @Test
    void withoutContextAddsNothing() {
        StringBuilder out = new StringBuilder();
        VanillaLogger.json(out, Level.INFO).with("service", "parties").info("started");
        assertEquals("\"level\":\"INFO\",\"msg\":\"started\",\"service\":\"parties\"}", afterTime(out));
    }

    /** {@code TestVanillaLogger_ExplicitAttributeWins}. */
    @Test
    void explicitAttributeWins() {
        StringBuilder out = new StringBuilder();
        Context ctx = Contexts.withCorrelationId(Context.root(), "from-context");
        VanillaLogger.json(out, Level.INFO).withContext(ctx).with("service", "relay").warn("delivery failed",
                "correlation_id", "from-message");
        assertEquals("\"level\":\"WARN\",\"msg\":\"delivery failed\",\"service\":\"relay\","
                + "\"correlation_id\":\"from-message\"}", afterTime(out));
    }

    /** Cada atributo del contexto cede ante el suyo, venga de {@code with} o de la llamada, y sólo ante el suyo. */
    @Test
    void eachContextAttributeYieldsToItsOwnKey() {
        UUID actorId = UUID.generate();
        Context ctx = Contexts.withCorrelationId(Context.root(), "corr");
        ctx = Contexts.withCausationId(ctx, "cause");
        ctx = Contexts.withActor(ctx, Actor.of(actorId, "Ada"));
        Tracer.Started started = new VanillaTracer().start(ctx, "test");
        String trace = started.span().spanContext().traceId();
        String span = started.span().spanContext().spanId();
        Capture capture = new Capture(Level.DEBUG);
        Logger logger = VanillaLogger.of(capture).withContext(started.context());

        logger.with("causation_id", "mine").info("m", "span_id", "s", "actor", "me");
        assertEquals(List.of(new Attr("causation_id", "mine"), new Attr("span_id", "s"), new Attr("actor", "me"),
                new Attr("correlation_id", "corr"), new Attr("trace_id", trace)), capture.records.get(0).attrs());

        logger.info("m", "trace_id", "t", "correlation_id", "c");
        assertEquals(List.of(new Attr("trace_id", "t"), new Attr("correlation_id", "c"),
                new Attr("causation_id", "cause"), new Attr("span_id", span), new Attr("actor", actorId.toString())),
                capture.records.get(1).attrs());
        started.span().end();
    }

    /** {@code TestVanillaLogger_TextAlsoReadsTheContext}. */
    @Test
    void textAlsoReadsTheContext() {
        StringBuilder out = new StringBuilder();
        Context ctx = Contexts.withCorrelationId(Context.root(), "corr-2");
        ctx = Traces.contextWithSpan(ctx, Traces.fromContext(ctx)); // un span vacío no añade nada
        ctx = Contexts.withActor(ctx, Actor.SYSTEM); // ni el actor del sistema
        VanillaLogger.text(out, Level.INFO).withContext(ctx).info("hello");
        String line = out.toString();
        assertTrue(line.startsWith("time=") && line.endsWith(" level=INFO msg=hello correlation_id=corr-2\n"), line);
    }

    @Test
    void recordsCarryLevelMessageAndTheCurrentTime() {
        Capture capture = new Capture(Level.DEBUG);
        Logger logger = VanillaLogger.of(capture);
        Instant before = Instant.now();
        logger.debug("d", "k", 1);
        logger.info("i");
        logger.warn("w");
        logger.error("e", "orphan");
        Instant after = Instant.now();
        assertEquals(List.of(Level.DEBUG, Level.INFO, Level.WARN, Level.ERROR),
                capture.records.stream().map(Record::level).toList());
        assertEquals(List.of("d", "i", "w", "e"), capture.records.stream().map(Record::message).toList());
        assertEquals(List.of(new Attr("k", 1)), capture.records.get(0).attrs());
        assertEquals(List.of(new Attr("!BADKEY", "orphan")), capture.records.get(3).attrs());
        for (Record r : capture.records) {
            assertFalse(r.time().isBefore(before) || r.time().isAfter(after));
        }
    }

    @Test
    void aDisabledLevelWritesNothing() {
        Capture capture = new Capture(Level.WARN);
        Logger logger = VanillaLogger.of(capture);
        logger.debug("d");
        logger.info("i");
        assertEquals(List.of(), capture.records);
        logger.warn("w");
        logger.error("e");
        assertEquals(2, capture.records.size());
        StringBuilder out = new StringBuilder();
        VanillaLogger.text(out, Level.ERROR).warn("w");
        assertEquals("", out.toString());
    }

    @Test
    void rejectsNulls() {
        assertThrows(NullPointerException.class, () -> VanillaLogger.of(null));
        assertThrows(NullPointerException.class, () -> VanillaLogger.of(new Capture(Level.INFO)).withContext(null));
    }

    /** Lo que {@code body} escribe en la salida estándar, que se repone al acabar. */
    private static String standardOutput(Supplier<Logger> make, String msg) {
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            Logger logger = make.get();
            logger.debug("hidden");
            logger.info(msg);
        } finally {
            System.setOut(original);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void standardWritesTextToStandardOutputFromInfo() {
        String out = standardOutput(VanillaLogger::standard, "hello there");
        assertTrue(out.startsWith("time=") && out.endsWith(" level=INFO msg=\"hello there\"\n"), out);
        assertEquals(1, out.lines().count());
    }

    @Test
    void forServiceWritesJsonWithTheFixedAttributes() {
        String full = standardOutput(() -> VanillaLogger.forService("parties", Optional.of("1.2.3"), Optional.of("pro")),
                "up");
        assertTrue(full.endsWith(
                "\"level\":\"INFO\",\"msg\":\"up\",\"service\":\"parties\",\"version\":\"1.2.3\",\"env\":\"pro\"}\n"), full);
        assertEquals(1, full.lines().count());
        String bare = standardOutput(() -> VanillaLogger.forService("parties", Optional.empty(), Optional.empty()), "up");
        assertTrue(bare.endsWith("\"level\":\"INFO\",\"msg\":\"up\",\"service\":\"parties\"}\n"), bare);
        String blank = standardOutput(() -> VanillaLogger.forService("parties", Optional.of(""), Optional.of("")), "up");
        assertTrue(blank.endsWith("\"msg\":\"up\",\"service\":\"parties\"}\n"), blank);
        String env = standardOutput(() -> VanillaLogger.forService("parties", Optional.of(""), Optional.of("pre")), "up");
        assertTrue(env.endsWith("\"msg\":\"up\",\"service\":\"parties\",\"env\":\"pre\"}\n"), env);
        String version = standardOutput(() -> VanillaLogger.forService("p", Optional.of("2"), Optional.empty()), "up");
        assertTrue(version.endsWith("\"msg\":\"up\",\"service\":\"p\",\"version\":\"2\"}\n"), version);
    }
}
