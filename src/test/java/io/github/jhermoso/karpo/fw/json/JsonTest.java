package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.DomainException;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.LongID;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.RequestID;
import io.github.jhermoso.karpo.fw.domain.approval.Status;
import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Las reglas 1 a 13 del códec, una a una (docs/correspondencias.md, §1.4). */
class JsonTest {

    @org.junit.jupiter.api.BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static RawJson raw(String text) {
        return RawJson.of(text);
    }

    private static JsonCodecException rejects(String json, Class<?> type) {
        return assertThrows(JsonCodecException.class, () -> Json.decode(raw(json), type), json);
    }

    // ---- Regla 1: record → objeto, con los nombres de los componentes ---------------------------

    record Scalars(String s, boolean b, int i, long l, double d, Boolean bb, Integer ii, Long ll, Double dd) {
    }

    @Test
    void aRecordIsAnObjectWithItsComponentsInAlphabeticalOrder() {
        Scalars v = new Scalars("é\"\n", true, -7, 1L << 40, 1.5, false, 0, -1L, 1e21);
        RawJson json = Json.encode(v);
        assertEquals("{\"b\":true,\"bb\":false,\"d\":1.5,\"dd\":1e+21,\"i\":-7,\"ii\":0,\"l\":1099511627776,"
                + "\"ll\":-1,\"s\":\"é\\\"\\n\"}", json.text());
        assertEquals(v, Json.decode(json, Scalars.class));
    }

    @Test
    void scalarsAtTheRoot() {
        assertEquals("\"a\"", Json.encode("a").text());
        assertEquals("true", Json.encode(true).text());
        assertEquals("12", Json.encode(12).text());
        assertEquals("12", Json.encode(12L).text());
        assertEquals("0.1", Json.encode(0.1).text());
        assertEquals("100", Json.encode(100.0).text(), "floats are written as Go writes them");
        assertEquals("a", Json.decode(raw("\"a\""), String.class));
        assertEquals(true, Json.decode(raw("true"), Boolean.class));
        assertEquals(12, Json.decode(raw("12"), Integer.class));
        assertEquals(12, Json.decode(raw(" 12 "), int.class));
        assertEquals(12L, Json.decode(raw("12"), long.class));
        assertEquals(12L, Json.decode(raw("12"), Long.class));
        assertEquals(0.5, Json.decode(raw("0.5"), double.class));
        assertEquals(1e3, Json.decode(raw("1e3"), Double.class));
        assertEquals(false, Json.decode(raw("false"), boolean.class));
    }

    @Test
    void scalarsOfTheWrongKindOrOutOfRangeAreRejected() {
        assertEquals("expected a string but found a number", rejects("1", String.class).getMessage());
        assertEquals("expected a boolean but found a string", rejects("\"true\"", boolean.class).getMessage());
        assertEquals("expected a number but found a string", rejects("\"1\"", int.class).getMessage());
        assertEquals("expected a number but found null", rejects("null", long.class).getMessage());
        assertEquals("expected a number but found a boolean", rejects("true", double.class).getMessage());
        assertEquals("expected an integer but found 1.0", rejects("1.0", int.class).getMessage());
        assertEquals("expected an integer but found 1e2", rejects("1e2", long.class).getMessage());
        assertEquals("the number 2147483648 is out of range", rejects("2147483648", int.class).getMessage());
        assertEquals("the number -2147483649 is out of range", rejects("-2147483649", int.class).getMessage());
        assertEquals(Integer.MAX_VALUE, Json.decode(raw("2147483647"), int.class));
        assertEquals(Integer.MIN_VALUE, Json.decode(raw("-2147483648"), int.class));
        assertEquals(Long.MAX_VALUE, Json.decode(raw("9223372036854775807"), long.class));
        assertEquals(Long.MIN_VALUE, Json.decode(raw("-9223372036854775808"), long.class));
        assertEquals("the number 9223372036854775808 is out of range", rejects("9223372036854775808", long.class).getMessage());
        assertEquals("the number 1e999 is out of range", rejects("1e999", double.class).getMessage());
        assertEquals("expected an object but found an array", rejects("[]", Scalars.class).getMessage());
        JsonCodecException nan = assertThrows(JsonCodecException.class, () -> Json.encode(Double.NaN));
        assertEquals("a number that is not finite has no JSON form", nan.getMessage());
        assertThrows(JsonCodecException.class, () -> Json.encode(Double.NEGATIVE_INFINITY));
    }

    @Test
    void theDocumentMustBeExactlyOneJsonValue() {
        for (String bad : List.of("{", "{} {}", " ", "{\"a\":}", "nul", "{'a':1}")) {
            JsonCodecException e = rejects(bad, Scalars.class);
            assertTrue(e.getMessage().startsWith("invalid JSON: "), e.getMessage());
        }
        assertInstanceOf(tools.jackson.core.JacksonException.class, rejects("{", Scalars.class).getCause());
        assertEquals("invalid JSON: the document is empty", rejects(" ", Scalars.class).getMessage());
        assertEquals("invalid JSON: more than one value", rejects("1 2", int.class).getMessage());
    }

    // ---- Regla 2: EventMeta aplanado -------------------------------------------------------------

    record Happened(EventMeta meta, String what) {
    }

    @Test
    void eventMetaIsFlattenedIntoTheEvent() {
        Instant at = Instant.parse("2026-03-04T05:06:07Z");
        Happened full = new Happened(new EventMeta("e1", at, Optional.of("t"), Optional.of("id"), OptionalLong.of(3)), "x");
        assertEquals("{\"aggregateId\":\"id\",\"aggregateType\":\"t\",\"aggregateVersion\":3,\"eventId\":\"e1\","
                + "\"occurredAt\":\"2026-03-04T05:06:07Z\",\"what\":\"x\"}", Json.encode(full).text());
        assertEquals(full, Json.decode(Json.encode(full), Happened.class));
        Happened bare = new Happened(new EventMeta("e1", at, Optional.empty(), Optional.empty(), OptionalLong.empty()), "x");
        assertEquals("{\"eventId\":\"e1\",\"occurredAt\":\"2026-03-04T05:06:07Z\",\"what\":\"x\"}", Json.encode(bare).text());
        assertEquals(bare, Json.decode(Json.encode(bare), Happened.class));
        // Lo que escribe Go para los valores cero se lee como ausente (regla 4).
        assertEquals(bare, Json.decode(raw("{\"eventId\":\"e1\",\"occurredAt\":\"2026-03-04T05:06:07Z\",\"what\":\"x\","
                + "\"aggregateType\":\"\",\"aggregateId\":null,\"aggregateVersion\":0}"), Happened.class));
        // Y también sola, como objeto.
        assertEquals("{\"eventId\":\"e1\",\"occurredAt\":\"2026-03-04T05:06:07Z\"}", Json.encode(bare.meta()).text());
        assertEquals("property \"eventId\": required property is missing",
                rejects("{\"occurredAt\":\"2026-03-04T05:06:07Z\",\"what\":\"x\"}", Happened.class).getMessage());
    }

    // ---- Reglas 3 y 4: omisión al escribir y valores cero al leer --------------------------------

    record Opt(Optional<String> text, OptionalLong number, Optional<UUID> id, Optional<Name> name, Optional<RawJson> raw,
               Optional<BigDecimal> amount, Optional<Integer> count, Optional<RequestID> request,
               Optional<Status> status) {

        static final Opt EMPTY = new Opt(Optional.empty(), OptionalLong.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void anEmptyOptionalDoesNotWriteItsKey() {
        assertEquals("{}", Json.encode(Opt.EMPTY).text());
        UUID id = UUID.parse("0190a5f0-0000-7000-8000-0000000000c0");
        Opt full = new Opt(Optional.of("t"), OptionalLong.of(5), Optional.of(id), Optional.of(Name.of("Ana")),
                Optional.of(raw("[1]")), Optional.of(new BigDecimal("1.50")), Optional.of(0),
                Optional.of(new RequestID(id)), Optional.of(Status.REJECTED));
        assertEquals("{\"amount\":\"1.5\",\"count\":0,\"id\":\"" + id + "\",\"name\":\"Ana\",\"number\":5,\"raw\":[1],"
                + "\"request\":\"" + id + "\",\"status\":\"rejected\",\"text\":\"t\"}", Json.encode(full).text());
        Opt read = Json.decode(Json.encode(full), Opt.class);
        assertEquals(new Opt(full.text(), full.number(), full.id(), full.name(), full.raw(),
                Optional.of(new BigDecimal("1.5")), full.count(), full.request(), full.status()), read);
    }

    @Test
    void absentNullAndTheGoZeroValueAreReadAsEmpty() {
        assertEquals(Opt.EMPTY, Json.decode(raw("{}"), Opt.class));
        assertEquals(Opt.EMPTY, Json.decode(raw("{\"text\":null,\"number\":null,\"id\":null,\"name\":null,\"raw\":null,"
                + "\"amount\":null,\"count\":null,\"request\":null,\"status\":null}"), Opt.class));
        assertEquals(Opt.EMPTY, Json.decode(raw("{\"text\":\"\",\"number\":0,\"id\":\"00000000-0000-0000-0000-000000000000\","
                + "\"name\":\"\",\"amount\":\"\",\"request\":\"00000000-0000-0000-0000-000000000000\",\"status\":\"\"}"),
                Opt.class));
        assertEquals(Opt.EMPTY, Json.decode(raw("{\"id\":\"\",\"request\":\"\"}"), Opt.class));
        // Un entero opcional que no es OptionalLong no tiene valor cero que signifique ausencia.
        assertEquals(Optional.of(0), Json.decode(raw("{\"count\":0}"), Opt.class).count());
        assertEquals(OptionalLong.of(-1), Json.decode(raw("{\"number\":-1}"), Opt.class).number());
        assertEquals(Optional.of(raw("\"\"")), Json.decode(raw("{\"raw\":\"\"}"), Opt.class).raw(),
                "an empty string is a JSON value for a raw payload");
        assertEquals("property \"number\": expected a number but found a string", rejects("{\"number\":\"1\"}", Opt.class).getMessage());
        assertEquals("property \"number\": expected an integer but found 1.5", rejects("{\"number\":1.5}", Opt.class).getMessage());
    }

    record Lists(List<String> always, Map<String, Integer> map, RawJson data, boolean flag, List<List<Name>> nested) {
    }

    @Test
    void aListWithoutOmitemptyIsAlwaysWrittenAndNullIsReadAsEmpty() {
        Lists empty = new Lists(List.of(), Map.of(), raw("null"), false, List.of());
        assertEquals("{\"always\":[],\"data\":null,\"flag\":false,\"map\":{},\"nested\":[]}", Json.encode(empty).text());
        assertEquals(empty, Json.decode(raw("{\"always\":null,\"map\":null,\"data\":null,\"flag\":false,\"nested\":null}"),
                Lists.class), "Go writes a nil slice or map as null; a null raw message is the JSON value null");
        Lists full = new Lists(List.of("a", "b"), Map.of("z", 1, "a", 2), raw("{\"k\":[]}"), true,
                List.of(List.of(Name.of("Ana")), List.of()));
        assertEquals("{\"always\":[\"a\",\"b\"],\"data\":{\"k\":[]},\"flag\":true,\"map\":{\"a\":2,\"z\":1},"
                + "\"nested\":[[\"Ana\"],[]]}", Json.encode(full).text());
        assertEquals(full, Json.decode(Json.encode(full), Lists.class));
        assertThrows(UnsupportedOperationException.class, () -> Json.decode(Json.encode(full), Lists.class).always().add("x"));
        assertThrows(UnsupportedOperationException.class, () -> Json.decode(Json.encode(full), Lists.class).map().put("x", 1));
    }

    @Test
    void aRequiredPropertyThatIsAbsentOrNullFails() {
        String base = "\"always\":[],\"map\":{},\"data\":1,\"flag\":true,\"nested\":[]";
        assertEquals(new Lists(List.of(), Map.of(), raw("1"), true, List.of()), Json.decode(raw("{" + base + "}"), Lists.class));
        for (String key : List.of("always", "map", "data", "flag", "nested")) {
            String without = "{" + base.replaceAll("\"" + key + "\":[^,]+,?", "").replaceAll(",$", "") + "}";
            assertEquals("property \"" + key + "\": required property is missing", rejects(without, Lists.class).getMessage());
        }
        assertEquals("property \"flag\": expected a boolean but found null",
                rejects("{\"always\":[],\"map\":{},\"data\":1,\"flag\":null,\"nested\":[]}", Lists.class).getMessage());
        assertEquals("property \"always\": expected an array but found an object",
                rejects("{\"always\":{},\"map\":{},\"data\":1,\"flag\":true,\"nested\":[]}", Lists.class).getMessage());
        assertEquals("property \"map\": expected an object but found an array",
                rejects("{\"always\":[],\"map\":[],\"data\":1,\"flag\":true,\"nested\":[]}", Lists.class).getMessage());
        // Las claves se emparejan distinguiendo mayúsculas (divergencia 46, a).
        assertEquals("property \"flag\": required property is missing",
                rejects("{\"always\":[],\"map\":{},\"data\":1,\"Flag\":true,\"nested\":[]}", Lists.class).getMessage());
    }

    // ---- Regla 5: identificadores ----------------------------------------------------------------

    record Ids(UUID uuid, LongID seq, PartyId party, InvoiceNo invoice) {
    }

    @Test
    void identifiers() {
        UUID id = UUID.parse("0190a5f0-0000-7000-8000-0000000000c0");
        Ids v = new Ids(id, new LongID(7), new PartyId(id), new InvoiceNo(42));
        RawJson json = Json.encode(v);
        assertEquals("{\"invoice\":{\"LongID\":42},\"party\":\"" + id + "\",\"seq\":7,\"uuid\":\"" + id + "\"}", json.text());
        assertEquals(v, Json.decode(json, Ids.class));
        assertEquals("\"" + id + "\"", Json.encode(id).text());
        assertEquals("{\"LongID\":42}", Json.encode(new InvoiceNo(42)).text());
        assertEquals(new InvoiceNo(-3), Json.decode(raw("{\"LongID\":-3,\"other\":1}"), InvoiceNo.class));
    }

    @Test
    void identifiersInTheWrongFormAreRejected() {
        assertEquals("expected an object with the key LongID but found a number", rejects("42", InvoiceNo.class).getMessage());
        assertEquals("required property \"LongID\" is missing", rejects("{\"longId\":42}", InvoiceNo.class).getMessage());
        assertEquals("required property \"LongID\" is missing", rejects("{\"LONGID\":42}", InvoiceNo.class).getMessage());
        assertEquals("expected a number but found a string", rejects("{\"LongID\":\"42\"}", InvoiceNo.class).getMessage());
        assertEquals("expected a number but found a string", rejects("\"7\"", LongID.class).getMessage());
        assertEquals("expected an identifier as a string but found a number", rejects("7", UUID.class).getMessage());
        assertEquals("expected an identifier as a string but found a number", rejects("7", PartyId.class).getMessage());
        JsonCodecException e = rejects("\"not-a-uuid\"", PartyId.class);
        assertInstanceOf(DomainException.class, e.getCause());
        assertTrue(e.getMessage().startsWith("the identifier rejected its content: "), e.getMessage());
        assertInstanceOf(DomainException.class, rejects("\"zz\"", UUID.class).getCause());
    }

    public static final class NoPublicConstructor extends io.github.jhermoso.karpo.fw.domain.UuidIdentifier {
        NoPublicConstructor(UUID value) {
            super(value);
        }
    }

    public static final class NoLongConstructor extends io.github.jhermoso.karpo.fw.domain.LongIdentifier {
        public NoLongConstructor() {
            super(1);
        }
    }

    @Test
    void aTypedIdentifierNeedsItsPublicConstructor() {
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.requireShape(NoPublicConstructor.class));
        assertEquals("type " + NoPublicConstructor.class.getTypeName()
                + " has no JSON form: there is no public constructor (UUID)", e.getMessage());
        e = assertThrows(JsonCodecException.class, () -> Json.encode(new NoLongConstructor()));
        assertEquals("type " + NoLongConstructor.class.getTypeName()
                + " has no JSON form: there is no public constructor (long)", e.getMessage());
    }

    // ---- Regla 6: Instant ------------------------------------------------------------------------

    @Test
    void instantsAreRfc3339InUtcWithoutTrailingZeros() {
        assertEquals("\"2026-03-04T05:06:07Z\"", Json.encode(Instant.parse("2026-03-04T05:06:07Z")).text());
        assertEquals("\"2026-03-04T05:06:07.1Z\"", Json.encode(Instant.parse("2026-03-04T05:06:07.100Z")).text());
        assertEquals("\"2026-03-04T05:06:07.000000001Z\"", Json.encode(Instant.parse("2026-03-04T05:06:07.000000001Z")).text());
        assertEquals("\"2026-03-04T05:06:07.99Z\"", Json.encode(Instant.parse("2026-03-04T05:06:07.990Z")).text());
        assertEquals("\"1970-01-01T00:00:00Z\"", Json.encode(Instant.EPOCH).text());
        assertEquals("\"0001-01-01T00:00:00Z\"", Json.encode(Instant.parse("0001-01-01T00:00:00Z")).text());
        assertEquals("\"2026-12-31T23:59:59.5Z\"", Json.encode(Instant.parse("2026-12-31T23:59:59.5Z")).text());
        assertEquals(Instant.parse("2026-03-04T05:06:07.5Z"), Json.decode(raw("\"2026-03-04T07:06:07.5+02:00\""), Instant.class));
        assertEquals(Instant.parse("2026-03-04T05:06:07Z"), Json.decode(raw("\"2026-03-04T05:06:07Z\""), Instant.class));
        assertEquals("expected a time as a string but found a number", rejects("0", Instant.class).getMessage());
        JsonCodecException e = rejects("\"yesterday\"", Instant.class);
        assertTrue(e.getMessage().startsWith("the time rejected its content: "), e.getMessage());
        assertInstanceOf(java.time.DateTimeException.class, e.getCause());
    }

    // ---- Regla 7: RawJson ------------------------------------------------------------------------

    record Carrier(RawJson data) {
    }

    @Test
    void rawJsonIsEmbeddedAndRewrittenCompactKeepingNumbersAsText() {
        Carrier v = new Carrier(raw(" { \"z\" : [ 1 , 2.50 , 1e2 ] , \"a\" : \"é\" } "));
        assertEquals("{\"data\":{\"a\":\"é\",\"z\":[1,2.50,1e2]}}", Json.encode(v).text(), "embedded, keys sorted");
        assertEquals(new Carrier(raw("{\"z\":[1,2.50,1e2],\"a\":\"é\"}")),
                Json.decode(raw("{\"data\": { \"z\" : [1, 2.50, 1e2], \"a\" : \"é\" }}"), Carrier.class),
                "read: compact, in the order it came");
        assertEquals(new Carrier(raw("\"x\"")), Json.decode(raw("{\"data\":\"x\"}"), Carrier.class));
        assertEquals(new Carrier(raw("true")), Json.decode(raw("{\"data\":true}"), Carrier.class));
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.encode(new Carrier(raw("{"))));
        assertTrue(e.getMessage().startsWith("invalid JSON: "), e.getMessage());
        assertEquals(raw("[1,{\"a\":null}]"), Json.decode(raw("[ 1, {\"a\": null} ]"), RawJson.class));
    }

    // ---- Reglas 8 y 9: texto del vocabulario y de las aprobaciones -------------------------------

    record Vocab(Name name, CountryCode country, Action action, Status status) {
    }

    @Test
    void vocabularyTextUsesTheFactoryAndWrapsItsRejection() {
        Vocab v = new Vocab(Name.of("Ana"), CountryCode.of("ES"), new Action("not validated"), Status.CANCELLED);
        RawJson json = Json.encode(v);
        assertEquals("{\"action\":\"not validated\",\"country\":\"ES\",\"name\":\"Ana\",\"status\":\"cancelled\"}", json.text());
        assertEquals(v, Json.decode(json, Vocab.class));
        assertEquals(Name.of("Ana"), Json.decode(raw("\"  Ana \""), Name.class), "the factory normalizes");
        JsonCodecException e = rejects("\"ZZZ\"", CountryCode.class);
        assertInstanceOf(ValidationException.class, e.getCause());
        assertEquals(CountryCode.class.getName() + " rejected its content: " + e.getCause().getMessage(), e.getMessage());
        assertEquals("expected a string but found a number", rejects("1", Name.class).getMessage());
        JsonCodecException empty = rejects("\"\"", Name.class);
        assertInstanceOf(ValidationException.class, empty.getCause(), "a required text type cannot be read from Go's zero value");
        JsonCodecException status = rejects("\"done\"", Status.class);
        assertInstanceOf(IllegalArgumentException.class, status.getCause());
        assertEquals("property \"status\": " + status.getMessage(),
                rejects("{\"action\":\"a\",\"country\":\"ES\",\"name\":\"Ana\",\"status\":\"done\"}", Vocab.class).getMessage());
    }

    // ---- Regla 10: propiedades desconocidas ------------------------------------------------------

    @Test
    void unknownPropertiesAreIgnored() {
        assertEquals(new Carrier(raw("1")), Json.decode(raw("{\"data\":1,\"extra\":{\"deep\":[1,2]},\"Data\":2}"), Carrier.class));
    }

    @Test
    void aRepeatedKeyTakesTheLastValueAsInGo() {
        assertEquals(new Carrier(raw("2")), Json.decode(raw("{\"data\":1,\"data\":2}"), Carrier.class));
    }

    // ---- Regla 11: orden y fingerprint -----------------------------------------------------------

    record Ordered(Map<String, Integer> zeta, String alpha) {
    }

    @Test
    void keysAndMapEntriesAreSortedSoTheFingerprintIsStable() {
        java.util.LinkedHashMap<String, Integer> one = new java.util.LinkedHashMap<>();
        one.put("b", 1);
        one.put("a", 2);
        java.util.LinkedHashMap<String, Integer> other = new java.util.LinkedHashMap<>();
        other.put("a", 2);
        other.put("b", 1);
        assertEquals("{\"alpha\":\"x\",\"zeta\":{\"a\":2,\"b\":1}}", Json.encode(new Ordered(one, "x")).text());
        assertEquals(Json.fingerprint(new Ordered(one, "x")), Json.fingerprint(new Ordered(other, "x")));
        assertNotEquals(Json.fingerprint(new Ordered(one, "x")), Json.fingerprint(new Ordered(one, "y")));
        assertEquals("2c26b46b68ffc68ff99b453c1d30413413422d706483bfa0f98a5e886266e7ae", sha256Of("foo"),
                "the reference digest of the test is the real SHA-256");
        assertEquals(sha256Of("\"foo\""), Json.fingerprint("foo"), "SHA-256 in hex of the encoded text");
        assertThrows(JsonCodecException.class, () -> Json.fingerprint(java.time.Duration.ZERO));
    }

    private static String sha256Of(String text) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    // ---- Valores dinámicos en la raíz ------------------------------------------------------------

    @Test
    void listsMapsAndOptionalsAtTheRootAreWrittenByTheirContent() {
        assertEquals("[1,\"a\",[true]]", Json.encode(List.of(1, "a", List.of(true))).text());
        assertEquals("{\"a\":[],\"b\":\"Ana\"}", Json.encode(Map.of("b", Name.of("Ana"), "a", List.of())).text());
        assertEquals("\"x\"", Json.encode(Optional.of("x")).text());
        assertEquals("null", Json.encode(Optional.empty()).text());
        assertEquals("a map with a key that is not a String has no JSON form",
                assertThrows(JsonCodecException.class, () -> Json.encode(Map.of(1, "a"))).getMessage());
        java.util.ArrayList<Object> withNull = new java.util.ArrayList<>();
        withNull.add(null);
        assertEquals("a null value has no JSON form",
                assertThrows(JsonCodecException.class, () -> Json.encode(withNull)).getMessage());
    }

    // ---- Constructores que rechazan --------------------------------------------------------------

    record Positive(int n) {
        Positive {
            if (n <= 0) {
                throw new IllegalArgumentException("n must be positive");
            }
        }
    }

    @Test
    void aConstructorThatRejectsIsACodecErrorWithItsCause() {
        assertEquals(new Positive(3), Json.decode(raw("{\"n\":3}"), Positive.class));
        JsonCodecException e = rejects("{\"n\":0}", Positive.class);
        assertEquals(Positive.class.getName() + " rejected its content: n must be positive", e.getMessage());
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
        assertEquals("n must be positive", e.getCause().getMessage());
    }

    record Holder(String s) {
    }

    @Test
    void aNullComponentCannotBeWritten() {
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.encode(new Holder(null)));
        assertEquals("property \"s\" of " + Holder.class.getName() + " is null", e.getMessage());
        assertNull(e.getCause());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> Json.encode(null));
        assertThrows(NullPointerException.class, () -> Json.decode(null, String.class));
        assertThrows(NullPointerException.class, () -> Json.decode(raw("1"), null));
        assertThrows(NullPointerException.class, () -> Json.fingerprint(null));
        assertThrows(NullPointerException.class, () -> Json.requireShape(null));
    }

    @Test
    void theExceptionKeepsMessageAndCause() {
        RuntimeException cause = new RuntimeException("boom");
        assertEquals("m", new JsonCodecException("m").getMessage());
        assertNull(new JsonCodecException("m").getCause());
        assertEquals(cause, new JsonCodecException("m", cause).getCause());
    }

    @Test
    @Timeout(10)
    void encodeAndDecodeFromManyThreads() {
        Instant at = Instant.parse("2026-03-04T05:06:07Z");
        Threads.race(8, i -> {
            for (int k = 0; k < 300; k++) {
                Happened v = new Happened(new EventMeta("e" + i, at, Optional.of("t"), Optional.empty(), OptionalLong.of(k + 1)),
                        "w" + k);
                assertEquals(v, Json.decode(Json.encode(v), Happened.class));
            }
        });
    }
}
