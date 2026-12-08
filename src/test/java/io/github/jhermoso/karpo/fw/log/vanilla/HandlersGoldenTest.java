package io.github.jhermoso.karpo.fw.log.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.testing.Golden;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

/**
 * Los dos manejadores contra lo que escribe {@code log/slog} de Go para los mismos registros
 * ({@code slog-text-go.tsv} y {@code slog-json-go.tsv}).
 */
class HandlersGoldenTest {

    private static final Instant AT = Instant.parse("2026-09-23T10:00:00Z");

    private static void add(Map<String, Record> cases, String name, Level level, String msg, Object... args) {
        cases.put(name, new Record(AT, level, msg, Attr.pairs(args)));
    }

    private static void attr(Map<String, Record> cases, String name, Object... args) {
        add(cases, name, Level.INFO, "m", args);
    }

    private static String chars(int... units) {
        StringBuilder b = new StringBuilder();
        for (int unit : units) {
            b.append((char) unit);
        }
        return b.toString();
    }

    /** Los mismos registros que construye el generador de Go, por nombre. */
    private static Map<String, Record> cases() {
        Map<String, Record> c = new LinkedHashMap<>();
        add(c, "plain", Level.INFO, "hello");
        add(c, "debug", Level.DEBUG, "d");
        add(c, "warn", Level.WARN, "w");
        add(c, "error", Level.ERROR, "e");
        add(c, "msg-space", Level.INFO, "user logged in");
        add(c, "msg-empty", Level.INFO, "");
        add(c, "msg-quote", Level.INFO, "say \"hi\"");
        attr(c, "str", "k", "v");
        attr(c, "two", "a", "1", "b", "2");
        attr(c, "empty", "k", "");
        attr(c, "space", "k", "a b");
        attr(c, "equals", "k", "a=b");
        attr(c, "quote", "k", "a\"b");
        attr(c, "backslash", "k", chars('a', 0x5C, 'b'));
        attr(c, "backslash-space", "k", chars('a', 0x5C, ' ', 'b'));
        attr(c, "newline", "k", chars('a', 0x0A, 'b'));
        attr(c, "tab", "k", chars('a', 0x09, 'b'));
        attr(c, "cr", "k", chars('a', 0x0D, 'b'));
        attr(c, "bs-ff", "k", chars('a', 0x08, 0x0C, 'b'));
        attr(c, "bell-vt", "k", chars('a', 0x07, 0x0B, 'b'));
        attr(c, "ctrl", "k", chars('a', 0x01, 'b'));
        attr(c, "del", "k", chars('a', 0x7F, 'b'));
        attr(c, "unicode", "k", "ñandú€");
        attr(c, "nbsp", "k", chars('a', 0xA0, 'b'));
        attr(c, "line-sep", "k", chars('a', 0x2028, 'b', 0x2029, 'c'));
        attr(c, "soft-hyphen", "k", chars('a', 0xAD, 'b'));
        attr(c, "c1", "k", chars('a', 0x85, 'b'));
        attr(c, "astral", "k", "a" + Character.toString(0x1F600) + "b");
        attr(c, "astral-private", "k", "a" + Character.toString(0xF0000) + "b");
        attr(c, "html", "k", "<a&b>");
        attr(c, "key-space", "a key", "v");
        attr(c, "key-empty", "", "v");
        attr(c, "key-quote", "a\"k", "v");
        attr(c, "int", "k", 7);
        attr(c, "int-neg", "k", Long.MIN_VALUE);
        attr(c, "int32", "k", (short) 42);
        attr(c, "bool-true", "k", true);
        attr(c, "bool-false", "k", false);
        attr(c, "float", "k", 1.5);
        attr(c, "float-int", "k", 3.0);
        attr(c, "float-zero", "k", 0.0);
        attr(c, "float-negzero", "k", -0.0);
        attr(c, "float-1e5", "k", 123456.0);
        attr(c, "float-1e6", "k", 1000000.0);
        attr(c, "float-1e20", "k", 1e20);
        attr(c, "float-1e21", "k", 1e21);
        attr(c, "float-1e-4", "k", 0.0001);
        attr(c, "float-1e-5", "k", 0.00001);
        attr(c, "float-1e-6", "k", 0.000001);
        attr(c, "float-1e-7", "k", 0.0000001);
        attr(c, "float-third", "k", 1.0 / 3.0);
        attr(c, "float32", "k", 0.1f);
        attr(c, "nan", "k", Double.NaN);
        attr(c, "inf", "k", Double.POSITIVE_INFINITY);
        attr(c, "neg-inf", "k", Double.NEGATIVE_INFINITY);
        attr(c, "nil", "k", null);
        attr(c, "error-value", "err", new IllegalStateException("db down"));
        attr(c, "error-quote", "err", new IllegalStateException("bad \"x\""));
        attr(c, "time", "at", Instant.parse("2026-01-02T03:04:05Z"));
        attr(c, "time-millis", "at", Instant.parse("2026-01-02T03:04:05.120Z"));
        attr(c, "time-nanos", "at", Instant.parse("2026-01-02T03:04:05.123456789Z"));
        attr(c, "dur-zero", "d", Duration.ZERO);
        attr(c, "dur-ns", "d", Duration.ofNanos(999));
        attr(c, "dur-us", "d", Duration.ofNanos(1500));
        attr(c, "dur-ms", "d", Duration.ofMillis(250));
        attr(c, "dur-ms-frac", "d", Duration.ofNanos(1234567));
        attr(c, "dur-s", "d", Duration.ofMillis(1500));
        attr(c, "dur-s-exact", "d", Duration.ofSeconds(1));
        attr(c, "dur-m", "d", Duration.ofSeconds(90));
        attr(c, "dur-h", "d", Duration.ofHours(2).plusSeconds(3).plusNanos(1));
        attr(c, "dur-neg", "d", Duration.ofMillis(-1500));
        attr(c, "dur-neg-us", "d", Duration.ofNanos(-2000));
        attr(c, "dur-min", "d", Duration.ofNanos(Long.MIN_VALUE));
        attr(c, "badkey-last", "a", 1, "orphan");
        attr(c, "badkey-type", 7, "a", 1);
        attr(c, "attr", new Attr("a", "b"), "c", 2);
        attr(c, "repeat", "k", 1, "k", 2);
        attr(c, "reserved", "msg", "x", "level", "y", "time", "z");
        c.put("record-time-120000000", new Record(AT.plusNanos(120000000), Level.INFO, "m", List.of()));
        c.put("record-time-123456789", new Record(AT.plusNanos(123456789), Level.INFO, "m", List.of()));
        return c;
    }

    private static void check(String resource, BiFunction<Appendable, Level, Handler> handler) {
        Map<String, Record> cases = cases();
        List<String> lines = Golden.text(HandlersGoldenTest.class, resource).lines().toList();
        assertEquals(cases.size(), lines.size());
        for (String line : lines) {
            int tab = line.indexOf('\t');
            String name = line.substring(0, tab);
            Record record = cases.get(name);
            assertTrue(record != null, "no case " + name);
            StringBuilder out = new StringBuilder();
            handler.apply(out, Level.DEBUG).handle(record);
            assertEquals(line.substring(tab + 1) + "\n", out.toString(), name);
        }
    }

    @Test
    void textMatchesSlog() {
        check("slog-text-go.tsv", TextHandler::new);
    }

    @Test
    void jsonMatchesSlog() {
        check("slog-json-go.tsv", JsonHandler::new);
    }

    private static String text(Object value) {
        StringBuilder out = new StringBuilder();
        new TextHandler(out, Level.DEBUG).handle(new Record(AT, Level.INFO, "m", List.of(new Attr("k", value))));
        return out.substring("time=2026-09-23T10:00:00.000Z level=INFO msg=m k=".length(), out.length() - 1);
    }

    private static String json(Object value) {
        StringBuilder out = new StringBuilder();
        new JsonHandler(out, Level.DEBUG).handle(new Record(AT, Level.INFO, "m", List.of(new Attr("k", value))));
        return out.substring("{\"time\":\"2026-09-23T10:00:00Z\",\"level\":\"INFO\",\"msg\":\"m\",\"k\":".length(),
                out.length() - 2);
    }

    /** Lo que la tabla de Go no puede decir: los tipos y los bordes propios de Java. */
    @Test
    void javaOnlyValues() {
        assertEquals("7", text((byte) 7));
        assertEquals("7", json((byte) 7));
        assertEquals("-3", json(-3));
        assertEquals("9", json(9L));
        assertEquals("\"[1, 2]\"", text(List.of(1, 2)));
        assertEquals("[1]", text(List.of(1)));
        assertEquals("\"[1, 2]\"", json(List.of(1, 2)));
        assertEquals("java.lang.IllegalStateException", text(new IllegalStateException()));
        assertEquals("\"java.lang.IllegalStateException\"", json(new IllegalStateException()));
        // Una duración que no cabe en 64 bits de nanosegundos se queda en el extremo.
        assertEquals(Long.toString(Long.MAX_VALUE), json(Duration.ofDays(365L * 400)));
        assertEquals(Long.toString(Long.MIN_VALUE), json(Duration.ofDays(-365L * 400)));
        assertEquals("2562047h47m16.854775807s", text(Duration.ofDays(365L * 400)));
        assertEquals("1h0m0s", text(Duration.ofHours(1)));
        assertEquals("1m0s", text(Duration.ofMinutes(1)));
        assertEquals("59.999999999s", text(Duration.ofSeconds(60).minusNanos(1)));
        assertEquals("1µs", text(Duration.ofNanos(1000)));
        assertEquals("1ms", text(Duration.ofMillis(1)));
        assertEquals("999.999µs", text(Duration.ofNanos(999_999)));
        assertEquals("999.999999ms", text(Duration.ofNanos(999_999_999)));
        assertEquals("1.001ms", text(Duration.ofNanos(1_001_000)));
        assertEquals("1.000001s", text(Duration.ofNanos(1_000_001_000)));
        assertEquals("1h1m1.1s", text(Duration.ofSeconds(3661).plusMillis(100)));
        assertEquals("59m59s", text(Duration.ofSeconds(3599)));
        assertEquals("1ns", text(Duration.ofNanos(1)));
        assertEquals("-1ns", text(Duration.ofNanos(-1)));
        // La hora trunca a milisegundos en texto y conserva lo justo en JSON.
        assertEquals("2026-01-02T03:04:05.009Z", text(Instant.parse("2026-01-02T03:04:05.009999999Z")));
        assertEquals("2026-01-02T03:04:05.090Z", text(Instant.parse("2026-01-02T03:04:05.090Z")));
        assertEquals("2026-01-02T03:04:05.900Z", text(Instant.parse("2026-01-02T03:04:05.900Z")));
        assertEquals("\"2026-01-02T03:04:05.000000001Z\"", json(Instant.parse("2026-01-02T03:04:05.000000001Z")));
        assertEquals("\"2026-01-02T03:04:05.1Z\"", json(Instant.parse("2026-01-02T03:04:05.100Z")));
    }

    /** Los bordes del entrecomillado y de los escapes. */
    @Test
    void quotingEdges() {
        String bs = chars(0x5C);
        String replacement = "\"" + bs + "ufffd\"";
        assertEquals("a~b", text("a~b"));
        assertEquals("\"a" + bs + "x1fb\"", text(chars('a', 0x1F, 'b')));
        assertEquals("\"a b" + bs + "x7f\"", text(chars('a', ' ', 'b', 0x7F)));
        assertEquals("\"a b" + bs + bs + "\"", text(chars('a', ' ', 'b', 0x5C)));
        assertEquals("\"a b" + bs + "u00ad\"", text(chars('a', ' ', 'b', 0xAD)));
        assertEquals("\"a bñ\"", text("a bñ"));
        assertEquals("\"a" + bs + "u0080\"", text(chars('a', 0x80)));
        assertEquals("\"" + bs + "uffff\"", text(chars(0xFFFF)));
        assertEquals("\"" + bs + "U0010ffff\"", text(Character.toString(0x10FFFF)));
        assertEquals("\"" + bs + "u3000\"", text(chars(0x3000)));
        assertEquals(chars('a', 0x301), text(chars('a', 0x301)));
        // Un sustituto suelto no es texto: sale el carácter de reemplazo, escapado.
        assertEquals(replacement, text(chars(0xD800)));
        assertEquals(replacement, text(chars(0xDFFF)));
        assertEquals("\"a" + bs + "ufffdb\"", text(chars('a', 0xD83D, 'b')));
        assertEquals("\"a" + bs + "ufffdb\"", json(chars('a', 0xD83D, 'b')));
        assertEquals("\"a" + bs + "ufffd\"", json(chars('a', 0xD83D)));
        assertEquals("\"" + bs + "ufffda\"", json(chars(0xDE00, 'a')));
        assertEquals("\"" + bs + "ufffd" + bs + "ufffd\"", json(chars(0xDE00, 0xD83D)));
        assertEquals("\"a" + bs + "u001fb" + bs + "u0000\"", json(chars('a', 0x1F, 'b', 0)));
        assertEquals("\"" + chars('a', 0x2027, 0x202A) + "\"", json(chars('a', 0x2027, 0x202A)));
        assertEquals("\"" + Character.toString(0x1F600) + "\"", json(Character.toString(0x1F600)));
    }

    @Test
    void levelsBelowTheMinimumAreNotEnabled() {
        Handler warn = new TextHandler(new StringBuilder(), Level.WARN);
        assertFalse(warn.enabled(Level.DEBUG));
        assertFalse(warn.enabled(Level.INFO));
        assertTrue(warn.enabled(Level.WARN));
        assertTrue(warn.enabled(Level.ERROR));
        assertTrue(new JsonHandler(new StringBuilder(), Level.DEBUG).enabled(Level.DEBUG));
        assertThrows(NullPointerException.class, () -> new JsonHandler(null, Level.INFO));
        assertThrows(NullPointerException.class, () -> new TextHandler(new StringBuilder(), null));
    }

    @Test
    void recordsAndAttrsAreValues() {
        assertThrows(NullPointerException.class, () -> new Attr(null, "v"));
        assertThrows(NullPointerException.class, () -> new Record(null, Level.INFO, "m", List.of()));
        assertThrows(NullPointerException.class, () -> new Record(AT, null, "m", List.of()));
        assertThrows(NullPointerException.class, () -> new Record(AT, Level.INFO, null, List.of()));
        List<Attr> attrs = new ArrayList<>(List.of(new Attr("a", 1)));
        Record r = new Record(AT, Level.INFO, "m", attrs);
        attrs.clear();
        assertEquals(List.of(new Attr("a", 1)), r.attrs());
        assertEquals(List.of(), Attr.pairs());
        assertEquals(List.of(new Attr("!BADKEY", "alone")), Attr.pairs("alone"));
        assertEquals(List.of(new Attr("!BADKEY", null), new Attr("a", null)), Attr.pairs(null, "a", null));
        assertEquals(List.of(new Attr("a", 1), new Attr("b", 2)), Attr.pairs(new Attr("a", 1), "b", 2));
        assertEquals("!BADKEY", Attr.BAD_KEY);
    }

    @Test
    void aFailingWriterLosesTheLineWithoutThrowing() {
        Appendable broken = new Appendable() {
            @Override
            public Appendable append(CharSequence csq) throws IOException {
                throw new IOException("disk full");
            }

            @Override
            public Appendable append(CharSequence csq, int start, int end) throws IOException {
                throw new IOException("disk full");
            }

            @Override
            public Appendable append(char c) throws IOException {
                throw new IOException("disk full");
            }
        };
        Handler h = new JsonHandler(broken, Level.INFO);
        h.handle(new Record(AT, Level.INFO, "m", List.of()));
        h.handle(new Record(AT, Level.INFO, "m", List.of()));
    }

    /** Un destino sin cerrojo propio: si el manejador no serializa, las líneas se mezclan o se pierden. */
    @Test
    void linesFromSeveralThreadsStayWhole() {
        StringBuilder out = new StringBuilder();
        Handler h = new TextHandler(out, Level.INFO);
        Threads.race(8, i -> {
            for (int j = 0; j < 500; j++) {
                h.handle(new Record(AT, Level.INFO, "m", List.of(new Attr("thread", i), new Attr("n", j))));
            }
        });
        List<String> lines = out.toString().lines().toList();
        assertEquals(4000, lines.size());
        assertEquals(4000, lines.stream().distinct().count());
        for (String line : lines) {
            assertTrue(line.matches("time=2026-09-23T10:00:00.000Z level=INFO msg=m thread=[0-7] n=[0-9]+"), line);
        }
    }
}
