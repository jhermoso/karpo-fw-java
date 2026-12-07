package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GoNetipTest {

    private static final List<List<String>> ROWS = GoTable.rows("netip-go.tsv");

    private static String describe(String s) {
        return GoNetip.parseAddr(s).map(a -> "valid " + a.is4() + " " + a.is4In6() + " " + a.zone()).orElse("invalid");
    }

    @Test
    void everyRowOfTheGoTableGivesWhatGoGave() {
        assertTrue(ROWS.size() >= 25, "the table has " + ROWS.size() + " rows");
        for (List<String> row : ROWS) {
            assertEquals(row.get(2), describe(row.get(1)), () -> "addr " + row.get(1));
        }
    }

    @Test
    void theRulesThePortBringsWithIt() {
        assertEquals(Optional.of(new GoNetip.Addr(true, false, "")), GoNetip.parseAddr("1.2.3.4"));
        assertEquals("invalid", describe("01.2.3.4"), "no leading zeros");
        assertEquals("invalid", describe("1.2.3"), "exactly four fields");
        assertEquals("invalid", describe("256.1.1.1"));
        assertEquals("valid false false ", describe("::1"));
        assertEquals("invalid", describe("1::2::3"), "only one ::");
        assertEquals("valid false true ", describe("::ffff:1.2.3.4"));
        assertEquals("valid false true ", describe("::FFFF:102:304"));
        assertEquals("valid false false ", describe("::1.2.3.4"));
        assertEquals("invalid", describe("1.2.3.4::"), "an embedded IPv4 only at the end");
        assertEquals("valid false false en0", describe("fe80::1%en0"));
        assertEquals("invalid", describe("fe80::1%"), "an empty zone");
        assertEquals("invalid", describe("1.2.3.4%en0"), "an IPv4 has no zone");
        assertEquals("invalid", describe("12345::1"), "groups of at most four digits");
    }
}
