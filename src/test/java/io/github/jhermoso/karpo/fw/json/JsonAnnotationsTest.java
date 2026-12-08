package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/**
 * Los patrones de anotación que usan los tipos de {@code application}, sobre tipos de prueba. El
 * códec sólo mira la presencia de las anotaciones de {@code jackson-annotations}.
 */
class JsonAnnotationsTest {

    @org.junit.jupiter.api.BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static RawJson raw(String text) {
        return RawJson.of(text);
    }

    // (1) Un opcional que en Go no lleva omitempty: se escribe siempre, "" si falta.

    record Letter(@JsonIgnore Optional<String> id, String body) {

        @JsonProperty("id")
        private String idOnTheWire() {
            return id.orElse("");
        }
    }

    @Test
    void anOptionalWrittenAlwaysThroughAPrivateProperty() {
        assertEquals("{\"body\":\"b\",\"id\":\"\"}", Json.encode(new Letter(Optional.empty(), "b")).text());
        assertEquals("{\"body\":\"b\",\"id\":\"7\"}", Json.encode(new Letter(Optional.of("7"), "b")).text());
        assertEquals(new Letter(Optional.empty(), "b"), Json.decode(raw("{\"body\":\"b\",\"id\":\"\"}"), Letter.class));
        assertEquals(new Letter(Optional.empty(), "b"), Json.decode(raw("{\"body\":\"b\"}"), Letter.class));
        assertEquals(new Letter(Optional.of("7"), "b"), Json.decode(raw("{\"body\":\"b\",\"id\":\"7\"}"), Letter.class));
    }

    // (2) Un enum con su texto.

    enum Level {
        LOW("low"),
        HIGH("high");

        private final String text;

        Level(String text) {
            this.text = text;
        }

        @JsonValue
        public String text() {
            return text;
        }

        @JsonCreator
        public static Level parse(String text) {
            for (Level l : values()) {
                if (l.text.equals(text)) {
                    return l;
                }
            }
            throw new IllegalArgumentException("unknown level: " + text);
        }
    }

    enum Lenient {
        ON("on"),
        OFF("off");

        private final String text;

        Lenient(String text) {
            this.text = text;
        }

        @JsonValue
        String text() {
            return text;
        }

        @JsonCreator
        static Lenient parse(String text) {
            return "on".equals(text) ? ON : OFF; // nunca falla, como AccessLevel
        }
    }

    enum NoCreator {
        ONE;

        @JsonValue
        String text() {
            return "one";
        }
    }

    enum NumericValue {
        ONE;

        @JsonValue
        int code() {
            return 1;
        }
    }

    record Levels(Level level, Optional<Level> other, Lenient lenient, NoCreator plain) {
    }

    @Test
    void anEnumWithJsonValueAndJsonCreator() {
        Levels v = new Levels(Level.HIGH, Optional.of(Level.LOW), Lenient.OFF, NoCreator.ONE);
        RawJson json = Json.encode(v);
        assertEquals("{\"lenient\":\"off\",\"level\":\"high\",\"other\":\"low\",\"plain\":\"one\"}", json.text());
        assertEquals(v, Json.decode(json, Levels.class));
        assertEquals(new Levels(Level.LOW, Optional.empty(), Lenient.OFF, NoCreator.ONE),
                Json.decode(raw("{\"lenient\":\"whatever\",\"level\":\"low\",\"other\":\"\",\"plain\":\"one\"}"), Levels.class),
                "a creator that never fails accepts anything; an empty text in an optional is absence");
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.decode(raw("\"medium\""), Level.class));
        assertEquals(Level.class.getName() + " rejected its content: unknown level: medium", e.getMessage());
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
        JsonCodecException plain = assertThrows(JsonCodecException.class, () -> Json.decode(raw("\"two\""), NoCreator.class));
        assertEquals("unknown value \"two\" for " + NoCreator.class.getName(), plain.getMessage());
        assertEquals("expected a string but found a number",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("1"), Level.class)).getMessage());
        assertEquals("expected a string but found null",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("null"), NoCreator.class)).getMessage());
        assertEquals("type " + NumericValue.class.getTypeName()
                        + " has no JSON form: an enum needs a @JsonValue method that returns its text",
                assertThrows(JsonCodecException.class, () -> Json.requireShape(NumericValue.class)).getMessage());
    }

    // (3) Renombrado de un componente y (4) omisión de la lista vacía, el mapa vacío y el falso.

    record Envelope(@JsonProperty("time") Instant occurredAt, @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> tags,
                    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> labels,
                    @JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean urgent,
                    @JsonInclude(JsonInclude.Include.NON_DEFAULT) long retries,
                    @JsonInclude(JsonInclude.Include.NON_DEFAULT) int size,
                    @JsonInclude(JsonInclude.Include.NON_DEFAULT) double ratio,
                    @JsonInclude(JsonInclude.Include.NON_EMPTY) String note,
                    @JsonInclude(JsonInclude.Include.NON_EMPTY) Optional<String> more,
                    @JsonInclude(JsonInclude.Include.NON_EMPTY) OptionalLong version,
                    @JsonInclude(JsonInclude.Include.ALWAYS) List<String> always) {
    }

    @Test
    void renamingAndOmittingTheGoZeroValue() {
        Instant at = Instant.parse("2026-03-04T05:06:07Z");
        Envelope empty = new Envelope(at, List.of(), Map.of(), false, 0, 0, 0, "", Optional.empty(), OptionalLong.empty(), List.of());
        assertEquals("{\"always\":[],\"time\":\"2026-03-04T05:06:07Z\"}", Json.encode(empty).text());
        assertEquals(empty, Json.decode(Json.encode(empty), Envelope.class), "absent keys are read as the zero value");
        assertEquals(empty, Json.decode(raw("{\"always\":[],\"time\":\"2026-03-04T05:06:07Z\",\"tags\":null,\"labels\":null,"
                + "\"urgent\":null,\"retries\":null,\"size\":null,\"ratio\":null,\"note\":null,\"more\":null,\"version\":null}"),
                Envelope.class), "null is Go's no-op for a key with omitempty");
        Envelope full = new Envelope(at, List.of("a"), Map.of("k", "v"), true, 3, 2, 0.5, "n", Optional.of("m"), OptionalLong.of(9), List.of("z"));
        assertEquals("{\"always\":[\"z\"],\"labels\":{\"k\":\"v\"},\"more\":\"m\",\"note\":\"n\",\"ratio\":0.5,\"retries\":3,"
                + "\"size\":2,\"tags\":[\"a\"],\"time\":\"2026-03-04T05:06:07Z\",\"urgent\":true,\"version\":9}",
                Json.encode(full).text());
        assertEquals(full, Json.decode(Json.encode(full), Envelope.class));
        assertEquals("property \"time\": required property is missing",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("{\"always\":[],\"occurredAt\":\"2026-03-04T05:06:07Z\"}"),
                        Envelope.class)).getMessage(), "the component name is not the key any more");
        assertEquals("property \"always\": required property is missing",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("{\"time\":\"2026-03-04T05:06:07Z\"}"),
                        Envelope.class)).getMessage());
    }

    record NoEmptyValue(@JsonInclude(JsonInclude.Include.NON_EMPTY) Instant at) {
    }

    @Test
    void omitemptyOnATypeWithoutAnEmptyValueStaysRequired() {
        Instant at = Instant.parse("2026-03-04T05:06:07Z");
        assertEquals("{\"at\":\"2026-03-04T05:06:07Z\"}", Json.encode(new NoEmptyValue(at)).text());
        assertEquals("property \"at\": required property is missing",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("{}"), NoEmptyValue.class)).getMessage());
    }

    // (5) Clase final con constructor privado y fábrica @JsonCreator que valida.

    static final class Account {

        private final String owner;
        private final List<String> roles;
        private final Optional<String> note;
        private final EventMeta meta;

        private Account(String owner, List<String> roles, Optional<String> note, EventMeta meta) {
            this.owner = owner;
            this.roles = List.copyOf(roles);
            this.note = note;
            this.meta = meta;
        }

        static Account of(String owner, String... roles) {
            return restore(owner, List.of(roles), Optional.empty(), new EventMeta("e", Instant.EPOCH, Optional.empty(),
                    Optional.empty(), OptionalLong.empty()));
        }

        @JsonCreator
        private static Account restore(@JsonProperty("owner") String owner, @JsonProperty("roles") List<String> roles,
                @JsonProperty("note") Optional<String> note, @JsonProperty("meta") EventMeta meta) {
            if (owner.isBlank()) {
                throw new IllegalArgumentException("owner is required");
            }
            return new Account(owner, roles, note, meta);
        }

        public String owner() {
            return owner;
        }

        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        public List<String> roles() {
            return roles;
        }

        public Optional<String> note() {
            return note;
        }

        public EventMeta meta() {
            return meta;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Account a && owner.equals(a.owner) && roles.equals(a.roles) && note.equals(a.note)
                    && meta.equals(a.meta);
        }

        @Override
        public int hashCode() {
            return Objects.hash(owner, roles, note, meta);
        }
    }

    @Test
    void aFinalClassWithAPrivateCreatorIsRevalidatedWhenRead() {
        Account account = Account.of("ana", "admin");
        RawJson json = Json.encode(account);
        assertEquals("{\"eventId\":\"e\",\"occurredAt\":\"1970-01-01T00:00:00Z\",\"owner\":\"ana\",\"roles\":[\"admin\"]}",
                json.text());
        assertEquals(account, Json.decode(json, Account.class));
        assertEquals(Account.of("luis"), Json.decode(raw("{\"eventId\":\"e\",\"occurredAt\":\"1970-01-01T00:00:00Z\","
                + "\"owner\":\"luis\"}"), Account.class));
        JsonCodecException e = assertThrows(JsonCodecException.class,
                () -> Json.decode(raw("{\"eventId\":\"e\",\"occurredAt\":\"1970-01-01T00:00:00Z\",\"owner\":\" \"}"), Account.class));
        assertEquals(Account.class.getName() + " rejected its content: owner is required", e.getMessage());
        assertInstanceOf(IllegalArgumentException.class, e.getCause());
    }

    static final class ByConstructor {

        private final int n;

        @JsonCreator
        ByConstructor(@JsonProperty("n") int n) {
            this.n = n;
        }

        public int n() {
            return n;
        }
    }

    static final class Unnamed {

        @JsonCreator
        Unnamed(int n) {
        }
    }

    static final class NoAccessor {

        @JsonCreator
        NoAccessor(@JsonProperty("n") int n) {
        }
    }

    static final class InstanceCreator {

        @JsonCreator
        InstanceCreator make(@JsonProperty("n") int n) {
            return this;
        }
    }

    @Test
    void creatorClassesNeedNamesAndAccessors() {
        assertEquals(5, Json.decode(raw("{\"n\":5}"), ByConstructor.class).n());
        assertEquals("{\"n\":5}", Json.encode(new ByConstructor(5)).text());
        assertEquals("type " + Unnamed.class.getTypeName() + " has no JSON form: every @JsonCreator parameter needs a @JsonProperty name",
                assertThrows(JsonCodecException.class, () -> Json.requireShape(Unnamed.class)).getMessage());
        assertEquals("type " + NoAccessor.class.getTypeName() + " has no JSON form: there is no public accessor n()",
                assertThrows(JsonCodecException.class, () -> Json.requireShape(NoAccessor.class)).getMessage());
        assertEquals("type " + InstanceCreator.class.getTypeName() + " has no JSON form",
                assertThrows(JsonCodecException.class, () -> Json.requireShape(InstanceCreator.class)).getMessage(),
                "a creator must be a constructor or a static method");
    }

    @Test
    void typesThatAreNotPublicAreReachedFromAnotherPackage() {
        Object secret = io.github.jhermoso.karpo.fw.testing.Hidden.secret("x");
        RawJson json = Json.encode(secret);
        assertEquals("{\"mood\":\"calm\",\"text\":\"x\"}", json.text());
        assertEquals(secret, Json.decode(json, io.github.jhermoso.karpo.fw.testing.Hidden.secretType()));
    }

    // Un tipo que sale como otro (@JsonValue), como Permission.

    record Code(@JsonValue String value) {
    }

    static final class Wrapped {

        private final List<Code> codes;

        private Wrapped(List<Code> codes) {
            this.codes = codes;
        }

        @JsonValue
        List<Code> codes() {
            return codes;
        }

        @JsonCreator
        static Wrapped of(List<Code> codes) {
            if (codes.isEmpty()) {
                throw new IllegalArgumentException("empty");
            }
            return new Wrapped(codes);
        }
    }

    static final class ValueWithoutCreator {

        @JsonValue
        String value() {
            return "x";
        }
    }

    record TwoComponentsValue(@JsonValue String a, String b) {
    }

    record Codes(Code one, Optional<Code> other, List<Code> many) {
    }

    @Test
    void aTypeWithJsonValueTakesTheFormOfItsValue() {
        Codes v = new Codes(new Code("A.b.C"), Optional.empty(), List.of(new Code("x")));
        assertEquals("{\"many\":[\"x\"],\"one\":\"A.b.C\"}", Json.encode(v).text());
        assertEquals(v, Json.decode(Json.encode(v), Codes.class));
        assertEquals(Optional.empty(), Json.decode(raw("{\"many\":[],\"one\":\"a\",\"other\":\"\"}"), Codes.class).other());
        assertEquals(Optional.of(new Code("b")),
                Json.decode(raw("{\"many\":[],\"one\":\"a\",\"other\":\"b\"}"), Codes.class).other());
        assertEquals("[\"a\",\"b\"]", Json.encode(Wrapped.of(List.of(new Code("a"), new Code("b")))).text());
        assertEquals(List.of(new Code("a")), Json.decode(raw("[\"a\"]"), Wrapped.class).codes());
        assertEquals(Wrapped.class.getName() + " rejected its content: empty",
                assertThrows(JsonCodecException.class, () -> Json.decode(raw("[]"), Wrapped.class)).getMessage());
        String needs = " has no JSON form: a @JsonValue type needs a @JsonCreator of one argument";
        assertEquals("type " + ValueWithoutCreator.class.getTypeName() + needs,
                assertThrows(JsonCodecException.class, () -> Json.requireShape(ValueWithoutCreator.class)).getMessage());
        assertEquals("type " + TwoComponentsValue.class.getTypeName() + needs,
                assertThrows(JsonCodecException.class, () -> Json.requireShape(TwoComponentsValue.class)).getMessage());
    }
}
