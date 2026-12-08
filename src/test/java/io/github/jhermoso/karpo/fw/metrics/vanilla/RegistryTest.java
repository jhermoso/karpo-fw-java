package io.github.jhermoso.karpo.fw.metrics.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.metrics.Counter;
import io.github.jhermoso.karpo.fw.metrics.Histogram;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.testing.Golden;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class RegistryTest {

    private static final Context CTX = Context.root();

    private static String text(Registry reg) {
        StringBuilder out = new StringBuilder();
        try {
            reg.writeText(out);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return out.toString();
    }

    /** Lo que sirve {@code handler()} por HTTP, comprobando el tipo de contenido. */
    private static String scrape(Registry reg) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", reg.handler());
        server.start();
        try (HttpClient client = HttpClient.newHttpClient()) {
            URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
            HttpResponse<String> res = client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, res.statusCode());
            assertEquals("text/plain; version=0.0.4; charset=utf-8", res.headers().firstValue("Content-Type").orElseThrow());
            return res.body();
        } finally {
            server.stop(0);
        }
    }

    /** {@code TestRegistry_ExposesACounterAndAHistogram}. */
    @Test
    void exposesACounterAndAHistogram() throws Exception {
        Registry reg = new Registry();
        Counter relayed = reg.counter(Metrics.OUTBOX_RELAYED, Metrics.UNIT_NONE, "Outbox messages relayed.");
        relayed.add(CTX, 1, "event_type", "parties.party-registered.v1", "outcome", "ok");
        relayed.add(CTX, 2, "event_type", "parties.party-registered.v1", "outcome", "ok");
        relayed.add(CTX, -5, "event_type", "parties.party-registered.v1", "outcome", "ok"); // nunca bajan
        relayed.add(CTX, Double.NaN, "event_type", "parties.party-registered.v1", "outcome", "ok");
        Histogram d = reg.histogram(Metrics.HTTP_SERVER_REQUEST_DURATION, Metrics.UNIT_SECONDS,
                "Duration of HTTP server requests.", 0.1, 1);
        d.record(CTX, 0.05, "method", "GET", "route", "/parties/{id}", "status", "200");
        d.record(CTX, 0.1, "method", "GET", "route", "/parties/{id}", "status", "200"); // límites inclusivos
        d.record(CTX, 30, "method", "GET", "route", "/parties/{id}", "status", "200");
        d.record(CTX, Double.NaN, "method", "GET", "route", "/parties/{id}", "status", "200");
        reg.gauge(Metrics.OUTBOX_OLDEST_PENDING_AGE, Metrics.UNIT_SECONDS, "Age of the oldest pending message.",
                () -> 12.5, "outbox", "integration");

        assertEquals(3, reg.counterValue(Metrics.OUTBOX_RELAYED, "event_type", "parties.party-registered.v1", "outcome", "ok"));
        assertEquals(3, reg.histogramCount(Metrics.HTTP_SERVER_REQUEST_DURATION, "method", "GET", "route", "/parties/{id}",
                "status", "200"));
        assertEquals(3, reg.histogramTotal(Metrics.HTTP_SERVER_REQUEST_DURATION));
        assertEquals(OptionalDouble.of(12.5), reg.gaugeValue(Metrics.OUTBOX_OLDEST_PENDING_AGE, "outbox", "integration"));

        String text = scrape(reg);
        assertEquals(text(reg), text);
        for (String want : List.of(
                "# TYPE karpo_outbox_relayed_total counter",
                "karpo_outbox_relayed_total{event_type=\"parties.party-registered.v1\",outcome=\"ok\"} 3",
                "# HELP http_server_request_duration_seconds Duration of HTTP server requests.",
                "# TYPE http_server_request_duration_seconds histogram",
                "http_server_request_duration_seconds_bucket{method=\"GET\",route=\"/parties/{id}\",status=\"200\",le=\"0.1\"} 2",
                "http_server_request_duration_seconds_bucket{method=\"GET\",route=\"/parties/{id}\",status=\"200\",le=\"1\"} 2",
                "http_server_request_duration_seconds_bucket{method=\"GET\",route=\"/parties/{id}\",status=\"200\",le=\"+Inf\"} 3",
                "http_server_request_duration_seconds_sum{method=\"GET\",route=\"/parties/{id}\",status=\"200\"} 30.15",
                "http_server_request_duration_seconds_count{method=\"GET\",route=\"/parties/{id}\",status=\"200\"} 3",
                "# TYPE karpo_outbox_oldest_pending_age_seconds gauge",
                "karpo_outbox_oldest_pending_age_seconds{outbox=\"integration\"} 12.5")) {
            assertTrue(text.contains(want + "\n"), "the exposition lacks " + want + "\n" + text);
        }
    }

    /** Sin nada que escribir, la respuesta HTTP es 200 y vacía. */
    @Test
    void anEmptyRegistryServesAnEmptyBody() throws Exception {
        assertEquals("", scrape(new Registry()));
    }

    /** {@code TestRegistry_SameNameSameInstrument}. */
    @Test
    void sameNameSameInstrument() {
        Registry reg = new Registry();
        reg.counter("x.total", "", "").add(CTX, 1);
        reg.counter("x.total", "", "").add(CTX, 1);
        assertEquals(2, reg.counterValue("x.total"));
        assertEquals("# TYPE x_total_total counter\nx_total_total 2\n", text(reg));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> reg.histogram("x.total", "", ""));
        assertEquals("metrics: \"x.total\" is already registered as another kind of instrument", e.getMessage());
        assertThrows(IllegalStateException.class, () -> reg.gauge("x.total", "", "", () -> 1));
        reg.histogram("h", "", "");
        assertThrows(IllegalStateException.class, () -> reg.counter("h", "", ""));
    }

    /** {@code TestRegistry_EscapesLabelValues}; el caso está en el dorado. */
    @Test
    void matchesTheGoExpositionLineByLine() {
        Registry reg = new Registry();
        Counter c = reg.counter("karpo.outbox.relayed", "", "Outbox messages relayed.");
        c.add(CTX, 1, "event_type", "parties.party-registered.v1", "outcome", "ok");
        c.add(CTX, 2, "event_type", "parties.party-registered.v1", "outcome", "ok");
        c.add(CTX, 1234567, "event_type", "big", "outcome", "ok");
        c.add(CTX, 0.5, "event_type", "big", "outcome", "error", "dangling");
        c.add(CTX, 1);
        Counter esc = reg.counter("9weird name-é", "", "Help with \\ backslash\nand a new line and \"quotes\".");
        esc.add(CTX, 1, "k:1 é", "a\"b\\c\nd", "0key", "");
        esc.add(CTX, 1e21, "a", "ñ");
        esc.add(CTX, 0.000001234, "a", "b");
        Histogram h = reg.histogram("http.server.request.duration", "s", "Duration of HTTP server requests.", 1, 0.1, 0.5);
        for (double v : new double[] {0.05, 0.1, 0.100001, 0.5, 1, 30, -1}) {
            h.record(CTX, v, "method", "GET", "route", "/parties/{id}");
        }
        h.record(CTX, 0.25, "method", "POST");
        h.record(CTX, Double.POSITIVE_INFINITY, "method", "INF");
        Histogram d = reg.histogram("default.buckets", "", "");
        d.record(CTX, 0.003);
        d.record(CTX, 7);
        d.record(CTX, 11);
        reg.histogram("never.recorded", "s", "No series: not written.");
        reg.counter("bytes.sent", "By", "").add(CTX, 1048576);
        reg.gauge("karpo.outbox.oldest_pending_age", "s", "Age of the oldest pending message.", () -> 12.5, "outbox",
                "integration");
        reg.gauge("karpo.outbox.oldest_pending_age", "s", "ignored help", () -> 0, "outbox", "audit");
        reg.gauge("plain.gauge", "", "", () -> -3);
        reg.gauge("nan.gauge", "", "", () -> Double.NaN);
        reg.gauge("inf.gauge", "", "", () -> Double.NEGATIVE_INFINITY);
        reg.gauge("gone.gauge", "", "Unregistered: not written.", () -> 1).unregister();

        List<String> expected = Golden.text(RegistryTest.class, "prometheus-go.txt").lines().toList();
        List<String> actual = text(reg).lines().toList();
        for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
            assertEquals(expected.get(i), actual.get(i), "line " + (i + 1));
        }
        assertEquals(expected.size(), actual.size());
        assertTrue(text(reg).endsWith("\n"));
    }

    @Test
    void bucketsAreCopiedSortedAndFixedByTheFirstRequest() {
        Registry reg = new Registry();
        double[] mine = {5, 1};
        Histogram h = reg.histogram("h", "", "", mine);
        mine[0] = 0.5; // el registro ya tiene su copia
        reg.histogram("h", "", "", 100, 200).record(CTX, 3); // los de la segunda petición se ignoran
        h.record(CTX, 1, "odd");
        assertEquals("# TYPE h histogram\nh_bucket{le=\"1\"} 1\nh_bucket{le=\"5\"} 2\nh_bucket{le=\"+Inf\"} 2\n"
                + "h_sum 4\nh_count 2\n", text(reg));
        assertEquals(2, reg.histogramCount("h"));
        assertEquals(2, reg.histogramCount("h", "odd"));
        assertEquals(0, reg.histogramCount("h", "k", "v"));
        assertEquals(0, reg.histogramCount("missing"));
        assertEquals(0, reg.histogramTotal("missing"));
        assertEquals(13, Registry.DEFAULT_BUCKETS.size());
        assertEquals(List.of(0.001, 0.0025, 0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0),
                Registry.DEFAULT_BUCKETS);
    }

    @Test
    void readersAnswerOnlyForTheirOwnKindAndSeries() {
        Registry reg = new Registry();
        reg.counter("c", "", "").add(CTX, 2, "k", "v");
        reg.histogram("h", "", "").record(CTX, 1, "k", "v");
        reg.histogram("h", "", "").record(CTX, 1, "k", "w");
        reg.gauge("g", "", "", () -> 7, "k", "v");
        assertEquals(2, reg.counterValue("c", "k", "v", "dangling"));
        assertEquals(0, reg.counterValue("c"));
        assertEquals(0, reg.counterValue("h", "k", "v"));
        assertEquals(0, reg.counterValue("missing"));
        assertEquals(0, reg.histogramCount("c", "k", "v"));
        assertEquals(2, reg.histogramTotal("h"));
        assertEquals(0, reg.histogramTotal("c"));
        assertEquals(OptionalDouble.of(7), reg.gaugeValue("g", "k", "v"));
        assertEquals(OptionalDouble.empty(), reg.gaugeValue("g"));
        assertEquals(OptionalDouble.empty(), reg.gaugeValue("c", "k", "v"));
        assertEquals(OptionalDouble.empty(), reg.gaugeValue("missing"));
        assertEquals(List.of(List.of("k", "v"), List.of("k", "w")), reg.seriesLabels("h"));
        assertEquals(List.of(), reg.seriesLabels("missing"));
        // Las etiquetas en otro orden son otra serie.
        reg.counter("c", "", "").add(CTX, 1, "a", "1", "b", "2");
        reg.counter("c", "", "").add(CTX, 1, "b", "2", "a", "1");
        assertEquals(1, reg.counterValue("c", "a", "1", "b", "2"));
        assertEquals(List.of(List.of("a", "1", "b", "2"), List.of("b", "2", "a", "1"), List.of("k", "v")),
                reg.seriesLabels("c"));
    }

    @Test
    void namesAreSanitizedAtTheEdgesOfEachRange() {
        Registry reg = new Registry();
        reg.counter("az`{AZ@[09/:_", "", "").add(CTX, 0); // sumar cero crea la serie
        reg.counter("0", "", "").add(CTX, 1, "z9`:", "v");
        assertEquals("# TYPE __total counter\n__total{z9__=\"v\"} 1\n"
                + "# TYPE az__AZ__09_:__total counter\naz__AZ__09_:__total 0\n", text(reg));
    }

    @Test
    void labelsAreKeptApartInTheSeriesKey() {
        Registry reg = new Registry();
        Counter c = reg.counter("c", "", "");
        c.add(CTX, 1, "a", "bc");
        c.add(CTX, 2, "ab", "c");
        assertEquals(1, reg.counterValue("c", "a", "bc"));
        assertEquals(2, reg.counterValue("c", "ab", "c"));
    }

    @Test
    void unregisteringAGaugeOnlyRemovesItsOwnSeries() {
        Registry reg = new Registry();
        Meter.Registration first = reg.gauge("g", "", "", () -> 1, "k", "v");
        Meter.Registration second = reg.gauge("g", "", "", () -> 2, "k", "v"); // sustituye la lectura
        assertEquals(OptionalDouble.of(2), reg.gaugeValue("g", "k", "v"));
        first.unregister(); // ya no es suya
        assertEquals(OptionalDouble.of(2), reg.gaugeValue("g", "k", "v"));
        second.unregister();
        second.unregister();
        assertEquals(OptionalDouble.empty(), reg.gaugeValue("g", "k", "v"));
        assertEquals(List.of(), reg.seriesLabels("g"));
        assertEquals("", text(reg));
    }

    /** {@code TestRegistry_ConcurrentUse}. */
    @Test
    void concurrentUse() {
        Registry reg = new Registry();
        Counter c = reg.counter("hits", "", "");
        Histogram h = reg.histogram("d", Metrics.UNIT_SECONDS, "");
        Threads.race(50, i -> {
            for (int j = 0; j < 100; j++) {
                c.add(CTX, 1, "k", "v");
                h.record(CTX, 0.01, "k", "v");
                text(reg);
            }
        });
        assertEquals(5000, reg.counterValue("hits", "k", "v"));
        assertEquals(5000, reg.histogramCount("d", "k", "v"));
    }

    /** {@code TestRegistry_ConcurrentRecordingAndExport}. */
    @Test
    void concurrentRecordingAndExport() {
        Registry reg = new Registry();
        Histogram h = reg.histogram("karpo.test.duration", "s", "");
        Counter c = reg.counter("karpo.test.total", "", "");
        Threads.race(8, i -> {
            for (int j = 0; j < 500; j++) {
                h.record(CTX, 0.01, "route", "/a");
                c.add(CTX, 1, "outcome", "ok");
                if (j % 100 == 0) {
                    text(reg);
                    reg.gauge("karpo.test.gauge", "", "", () -> 1, "n", Integer.toString(j)).unregister();
                }
            }
        });
        assertEquals(4000, reg.histogramCount("karpo.test.duration", "route", "/a"));
        assertEquals(4000, reg.counterValue("karpo.test.total", "outcome", "ok"));
        assertEquals(List.of(), reg.seriesLabels("karpo.test.gauge"));
    }

    /** {@code TestRegisterRuntime}, con los indicadores de la JVM. */
    @Test
    void registerRuntime() {
        Registry reg = new Registry();
        Registry.registerRuntime(reg);
        assertTrue(reg.gaugeValue("jvm.threads").orElseThrow() >= 1);
        assertTrue(reg.gaugeValue("jvm.memory.heap").orElseThrow() > 0);
        System.gc();
        assertTrue(reg.gaugeValue("jvm.gc.cycles").orElseThrow() >= 1);
        String text = text(reg);
        for (String want : List.of("\njvm_threads ", "\njvm_memory_heap_bytes ", "jvm_gc_cycles ",
                "# HELP jvm_threads Live threads.\n", "# HELP jvm_memory_heap_bytes Bytes of heap memory in use.\n",
                "# HELP jvm_gc_cycles Completed garbage collection cycles.\n")) {
            assertTrue(text.contains(want), "the exposition lacks " + want + "\n" + text);
        }
        assertEquals(0, Registry.gcCycles(new long[] {}));
        assertEquals(5, Registry.gcCycles(new long[] {2, -1, 3, 0}));
    }

    /** {@code TestNoop}. */
    @Test
    void noop() {
        Meter m = Meter.noop();
        m.counter("a", "", "").add(CTX, 1);
        m.histogram("b", "", "").record(CTX, 1);
        m.gauge("c", "", "", () -> 1).unregister();
        assertEquals("s", Metrics.UNIT_SECONDS);
        assertEquals("", Metrics.UNIT_NONE);
    }
}
