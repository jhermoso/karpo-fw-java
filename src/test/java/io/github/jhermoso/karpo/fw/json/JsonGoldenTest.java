package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.LongID;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.Approved;
import io.github.jhermoso.karpo.fw.domain.approval.Cancelled;
import io.github.jhermoso.karpo.fw.domain.approval.Rejected;
import io.github.jhermoso.karpo.fw.domain.approval.Requested;
import io.github.jhermoso.karpo.fw.domain.approval.Target;
import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.CurrencyCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
import io.github.jhermoso.karpo.fw.domain.vocab.Decimals;
import io.github.jhermoso.karpo.fw.domain.vocab.Description;
import io.github.jhermoso.karpo.fw.domain.vocab.Email;
import io.github.jhermoso.karpo.fw.domain.vocab.IBAN;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.domain.vocab.Percentage;
import io.github.jhermoso.karpo.fw.domain.vocab.Phone;
import io.github.jhermoso.karpo.fw.domain.vocab.RegionCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Remark;
import io.github.jhermoso.karpo.fw.domain.vocab.Tag;
import io.github.jhermoso.karpo.fw.domain.vocab.URL;
import io.github.jhermoso.karpo.fw.testing.Golden;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/** Los dorados de T4: lo que escribe Go 1.27.0 con karpo-fw-go v0.5.0 para los mismos valores. */
class JsonGoldenTest {

    @org.junit.jupiter.api.BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static final Instant AT = Instant.parse("2026-03-04T05:06:07Z");
    private static final UUID COMPANY = UUID.parse("0190a5f0-0000-7000-8000-0000000000c0");
    private static final UUID REQUESTER = UUID.parse("0190a5f0-0000-7000-8000-0000000000d0");
    private static final UUID APPROVER = UUID.parse("0190a5f0-0000-7000-8000-0000000000e0");
    private static final Action ACTION = new Action("purchases.supplier.block");
    private static final Target TARGET = new Target("purchases.supplier", "42");

    private static EventMeta meta(long version) {
        return new EventMeta("0190a5f0-0000-7000-8000-000000000001", AT, Optional.of("approval.request"),
                Optional.of("0190a5f0-0000-7000-8000-0000000000aa"), OptionalLong.of(version));
    }

    /** Escribir da el árbol del dorado y leer el dorado da el valor. */
    private static <T> void assertGolden(String golden, T value, Class<T> type) {
        JsonTrees.assertSameTree(golden, Json.encode(value).text());
        assertEquals(value, Json.decode(RawJson.of(golden), type));
    }

    @Test
    void approvalEvents() {
        String file = Golden.text(JsonGoldenTest.class, "approval-go.json");
        // La carga se reescribe compacta al leer, en el orden en que viene: el valor esperado la lleva así.
        Requested requested = new Requested(meta(1), COMPANY, ACTION, TARGET,
                Optional.of(RawJson.of("{\"reason\":\"impago\",\"n\":[1,2.5,true,null]}")), Optional.of("impago"), REQUESTER);
        assertGolden(JsonTrees.at(file, "requested"), requested, Requested.class);
        assertGolden(JsonTrees.at(file, "requestedNoPayload"),
                new Requested(meta(1), COMPANY, ACTION, TARGET, Optional.empty(), Optional.empty(), REQUESTER),
                Requested.class);
        assertGolden(JsonTrees.at(file, "approved"), new Approved(meta(2), COMPANY, ACTION, TARGET,
                Optional.of(RawJson.of("{\"reason\":\"impago\"}")), REQUESTER, APPROVER, Optional.of("vale")), Approved.class);
        assertGolden(JsonTrees.at(file, "rejected"), new Rejected(meta(2), COMPANY, ACTION, TARGET, Optional.empty(),
                REQUESTER, APPROVER, Optional.of("no")), Rejected.class);
        assertGolden(JsonTrees.at(file, "cancelled"), new Cancelled(meta(2), COMPANY, ACTION, TARGET, Optional.empty(),
                REQUESTER, REQUESTER, Optional.empty()), Cancelled.class);
    }

    /** El evento de prueba del programa de Go: los tres identificadores y horas con 0, 3, 6 y 9 decimales. */
    record Sample(EventMeta meta, PartyId party, InvoiceNo invoice, LongID seq, Instant t0, Instant t3, Instant t6,
                  Instant t9) {
    }

    record Timed(Instant t) {
    }

    @Test
    void identifiersInstantsAndEventMeta() {
        String file = Golden.text(JsonGoldenTest.class, "sample-go.json");
        PartyId party = new PartyId(UUID.parse("0190a5f0-0000-7000-8000-0000000000f0"));
        assertGolden(JsonTrees.at(file, "full"), new Sample(meta(1), party, new InvoiceNo(42), new LongID(7), AT,
                AT.plusMillis(120), AT.plusNanos(123_450_000), AT.plusNanos(123_456_789)), Sample.class);
        assertGolden(JsonTrees.at(file, "minimal"),
                new Sample(new EventMeta("e-1", AT, Optional.empty(), Optional.empty(), OptionalLong.empty()), party,
                        new InvoiceNo(-1), new LongID(0), AT, AT.plusMillis(1), AT.plusNanos(1_000), AT.plusNanos(1)),
                Sample.class);
        // Al leer vale cualquier desplazamiento; al escribir, siempre UTC.
        Timed read = Json.decode(RawJson.of(JsonTrees.at(file, "offset")), Timed.class);
        assertEquals(new Timed(AT.plusMillis(500)), read);
        assertEquals("{\"t\":\"2026-03-04T05:06:07.5Z\"}", Json.encode(read).text());
    }

    record Texts(Name name, Description description, Remark remark, Tag tag, CountryCode country, CurrencyCode currency,
                 RegionCode region, Email email, Phone phone, URL url, IBAN iban, Date date, Percentage percentage) {
    }

    @Test
    void theThirteenTextTypes() {
        String file = Golden.text(JsonGoldenTest.class, "vocab-text-go.json");
        Texts texts = new Texts(Name.of("  Ana   García "), Description.of("Una descripción"), Remark.of("nota"),
                Tag.of("Urgente"), CountryCode.of("es"), CurrencyCode.of("eur"), RegionCode.of("es-md"),
                Email.of("Ana@Example.COM"), Phone.of("+34 600 123 456"), URL.of("https://example.com/a?b=1"),
                IBAN.of("ES91 2100 0418 4502 0005 1332"), Date.of(2025, 12, 24), Percentage.of("21.50"));
        JsonTrees.assertSameTree(file, Json.encode(texts).text());
        Texts read = Json.decode(RawJson.of(file), Texts.class);
        assertEquals(texts.name(), read.name());
        assertEquals(texts.description(), read.description());
        assertEquals(texts.remark(), read.remark());
        assertEquals(texts.tag(), read.tag());
        assertEquals(texts.country(), read.country());
        assertEquals(texts.currency(), read.currency());
        assertEquals(texts.region(), read.region());
        assertEquals(texts.email(), read.email());
        assertEquals(texts.phone(), read.phone());
        assertEquals(texts.url(), read.url());
        assertEquals(texts.iban(), read.iban());
        assertEquals(texts.date(), read.date());
        assertTrue(Decimals.equal(texts.percentage().points(), read.percentage().points()));
        assertEquals("\"21.5\"", JsonTrees.at(file, "percentage"), "Go writes the points without the % sign");
    }

    record Dec(BigDecimal d) {
    }

    @Test
    void decimals() {
        String file = Golden.text(JsonGoldenTest.class, "decimal-go.json");
        List<String> values = List.of("12.50", "0", "-3.75", "123456789012345678901234567890",
                "0.000000000000000000001234", "100", "-0.0", "1000000.10");
        for (String v : values) {
            String golden = JsonTrees.at(file, v);
            JsonTrees.assertSameTree(golden, Json.encode(new Dec(new BigDecimal(v))).text());
            assertTrue(Decimals.equal(new BigDecimal(v), Json.decode(RawJson.of(golden), Dec.class).d()), v);
        }
        assertEquals("{\"d\":\"12.5\"}", Json.encode(new Dec(new BigDecimal("12.50"))).text());
        // El mismo valor como número JSON se lee igual, sin pasar por double.
        assertEquals(new BigDecimal("12.50"), Json.decode(RawJson.of("{\"d\":12.50}"), Dec.class).d());
        assertEquals(new BigDecimal("123456789012345678901234567890.10"),
                Json.decode(RawJson.of("{\"d\":123456789012345678901234567890.10}"), Dec.class).d());
        assertEquals(new BigDecimal("-7"), Json.decode(RawJson.of("{\"d\":-7}"), Dec.class).d());
        // Con exponente lanza, como cadena y como número (divergencia 47).
        for (String bad : List.of("{\"d\":\"1e3\"}", "{\"d\":1e3}", "{\"d\":1.5E-3}", "{\"d\":\"abc\"}", "{\"d\":true}",
                "{\"d\":[1]}")) {
            assertThrows(JsonCodecException.class, () -> Json.decode(RawJson.of(bad), Dec.class), bad);
        }
    }
}
