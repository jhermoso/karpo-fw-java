package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** El analizador traducido, contra net/url.Parse y URL.String de Go, sin las reglas de {@link URL}. */
class GoUrlTest {

    private static final List<List<String>> ROWS = GoTable.rows("url-raw-go.tsv");

    private static String describe(String s) {
        return GoUrl.parse(s).map(u -> "ok " + u.string() + "\n" + u.scheme() + "\n" + u.host() + "\n" + u.isAbs())
            .orElse("err");
    }

    @Test
    void everyRowOfTheGoTableGivesWhatGoGave() {
        assertTrue(ROWS.size() >= 200, "the table has " + ROWS.size() + " rows");
        for (List<String> row : ROWS) {
            assertEquals(row.get(2), describe(row.get(1)), () -> "parse " + row.get(1));
        }
    }

    @Test
    void relativeAndOpaqueFormsAreWrittenBackAsGoWritesThem() {
        assertEquals("ok a/b\n\n\nfalse", describe("a/b"));
        assertEquals("ok mailto:a@b?x#y\nmailto\n\ntrue", describe("mailto:a@b?x#y"));
        assertEquals("ok *\n\n\nfalse", describe("*"));
        assertEquals("ok x:///p\nx\n\ntrue", describe("x:///p"));
        assertEquals("err", describe(":a"));
        assertEquals("err", describe("http://a b/"));
    }

    @Test
    void setHostTakesARealString() {
        GoUrl u = GoUrl.parse("http://X/").orElseThrow();
        u.setHost("ñ");
        assertEquals("ñ", u.host());
        assertEquals("http://%C3%B1/", u.string());
    }
}
