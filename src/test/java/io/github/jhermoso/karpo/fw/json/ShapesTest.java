package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.PageRequest;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.Request;
import io.github.jhermoso.karpo.fw.domain.approval.Requested;
import io.github.jhermoso.karpo.fw.domain.approval.Resolution;
import io.github.jhermoso.karpo.fw.domain.approval.State;
import io.github.jhermoso.karpo.fw.domain.approval.Target;
import io.github.jhermoso.karpo.fw.domain.traits.Activation;
import io.github.jhermoso.karpo.fw.domain.traits.Validity;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.math.BigInteger;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** La regla 12: sólo tiene forma JSON lo que tiene regla; lo demás lanza, al escribir y al leer. */
class ShapesTest {

    @org.junit.jupiter.api.BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static String rejected(Class<?> type) {
        JsonCodecException shape = assertThrows(JsonCodecException.class, () -> Json.requireShape(type));
        JsonCodecException read = assertThrows(JsonCodecException.class, () -> Json.decode(RawJson.of("{}"), type));
        assertEquals(shape.getMessage(), read.getMessage(), "decoding fails with the same verdict, before parsing");
        return shape.getMessage();
    }

    private static String noForm(Class<?> type) {
        return "type " + type.getTypeName() + " has no JSON form";
    }

    @Test
    void domainTypesWithoutARuleHaveNoForm() {
        for (Class<?> type : List.of(Activation.class, PageRequest.class, Validity.class, State.class, Action.Segments.class,
                Request.class, Resolution.class)) {
            assertEquals(noForm(type), rejected(type));
        }
        assertEquals(noForm(Activation.class),
                assertThrows(JsonCodecException.class, () -> Json.encode(new Activation())).getMessage());
        assertEquals(noForm(Action.Segments.class), assertThrows(JsonCodecException.class,
                () -> Json.encode(new Action.Segments("a", "b", "c"))).getMessage());
    }

    @Test
    void jdkTypesOutsideTheListHaveNoForm() {
        for (Class<?> type : List.of(Duration.class, LocalDate.class, byte[].class, String[].class, Object.class, float.class,
                Float.class, short.class, Short.class, byte.class, char.class, Character.class, BigInteger.class, Set.class,
                java.util.Date.class, java.util.UUID.class, Void.class, Number.class)) {
            assertEquals(noForm(type), rejected(type));
        }
        assertEquals(noForm(Duration.class),
                assertThrows(JsonCodecException.class, () -> Json.encode(Duration.ZERO)).getMessage());
        assertEquals(noForm(Set.of(1).getClass()),
                assertThrows(JsonCodecException.class, () -> Json.encode(Set.of(1))).getMessage());
    }

    @Test
    void genericContainersNeedTheirArgument() {
        for (Class<?> type : List.of(List.class, Map.class, Optional.class)) {
            assertEquals(noForm(type), rejected(type));
        }
    }

    enum Plain { A, B }

    interface Shape {
    }

    abstract static class Base {
    }

    static final class NotARecord {
    }

    record WithActivation(String name, Activation activation) {
    }

    record WithDuration(Duration d) {
    }

    record WithLocalDate(LocalDate d) {
    }

    record WithBytes(byte[] b) {
    }

    record WithObject(Object o) {
    }

    record WithPlainEnum(Plain p) {
    }

    record WithFloat(float f) {
    }

    record WithSet(Set<String> s) {
    }

    record WithIntKeys(Map<Integer, String> m) {
    }

    record WithInterface(Shape s) {
    }

    record WithAbstract(Base b) {
    }

    record WithAbstractId(UuidIdentifier id) {
    }

    record WithClass(NotARecord n) {
    }

    record WithNested(List<Map<String, Optional<Activation>>> deep) {
    }

    record WithListOfActivation(List<Activation> list) {
    }

    record WithWildcard(List<?> list) {
    }

    record WithRawList(@SuppressWarnings("rawtypes") List list) {
    }

    record Generic<T>(T value) {
    }

    record WithGenericArray(List<String>[] arrays) {
    }

    record Outer(String ok, Inner inner) {
    }

    record Inner(List<WithDuration> items) {
    }

    record WithState(Requested fine, State state) {
    }

    @Test
    void aRecordWithAComponentWithoutFormIsRejectedAndTheMessageSaysWhere() {
        assertEquals(noForm(Activation.class) + " (at WithActivation.activation)", rejected(WithActivation.class));
        assertEquals(noForm(Duration.class) + " (at WithDuration.d)", rejected(WithDuration.class));
        assertEquals(noForm(LocalDate.class) + " (at WithLocalDate.d)", rejected(WithLocalDate.class));
        assertEquals(noForm(byte[].class) + " (at WithBytes.b)", rejected(WithBytes.class));
        assertEquals(noForm(Object.class) + " (at WithObject.o)", rejected(WithObject.class));
        assertEquals(noForm(Plain.class) + ": an enum needs a @JsonValue method that returns its text (at WithPlainEnum.p)",
                rejected(WithPlainEnum.class));
        assertEquals(noForm(float.class) + " (at WithFloat.f)", rejected(WithFloat.class));
        assertEquals("type java.util.Set<java.lang.String> has no JSON form (at WithSet.s)", rejected(WithSet.class));
        assertEquals("type java.util.Map<java.lang.Integer, java.lang.String> has no JSON form: a map key must be a String"
                + " (at WithIntKeys.m)", rejected(WithIntKeys.class));
        assertEquals(noForm(Shape.class) + " (at WithInterface.s)", rejected(WithInterface.class));
        assertEquals(noForm(Base.class) + " (at WithAbstract.b)", rejected(WithAbstract.class));
        assertEquals(noForm(UuidIdentifier.class) + " (at WithAbstractId.id)", rejected(WithAbstractId.class));
        assertEquals(noForm(NotARecord.class) + " (at WithClass.n)", rejected(WithClass.class));
        assertEquals(noForm(Activation.class) + " (at WithNested.deep[]{})", rejected(WithNested.class));
        assertEquals(noForm(Activation.class) + " (at WithListOfActivation.list[])", rejected(WithListOfActivation.class));
        assertEquals("type ? has no JSON form (at WithWildcard.list[])", rejected(WithWildcard.class));
        assertEquals(noForm(List.class) + " (at WithRawList.list)", rejected(WithRawList.class));
        assertEquals("type T has no JSON form (at Generic.value)", rejected(Generic.class));
        assertEquals("type java.util.List<java.lang.String>[] has no JSON form (at WithGenericArray.arrays)",
                rejected(WithGenericArray.class));
        assertEquals(noForm(Duration.class) + " (at Outer.inner.items[].d)", rejected(Outer.class));
        assertEquals(noForm(State.class) + " (at WithState.state)", rejected(WithState.class));
        assertEquals(noForm(Plain.class) + ": an enum needs a @JsonValue method that returns its text", rejected(Plain.class));
        assertEquals(noForm(Shape.class), rejected(Shape.class));
        assertEquals(noForm(Base.class), rejected(Base.class));
        assertEquals(noForm(NotARecord.class), rejected(NotARecord.class));
    }

    @Test
    void writingAValueWithoutFormFailsToo() {
        assertEquals(noForm(Activation.class) + " (at WithActivation.activation)", assertThrows(JsonCodecException.class,
                () -> Json.encode(new WithActivation("x", new Activation()))).getMessage());
        assertEquals(noForm(Duration.class) + " (at WithDuration.d)", assertThrows(JsonCodecException.class,
                () -> Json.encode(List.of(new WithDuration(Duration.ZERO)))).getMessage());
    }

    record Node(String name, List<Node> children, Optional<Node> parent) {
    }

    record Ping(Optional<Pong> pong) {
    }

    record Pong(Optional<Ping> ping) {
    }

    record BadPing(Optional<BadPong> pong) {
    }

    record BadPong(Optional<BadPing> ping, Duration d) {
    }

    @Test
    void cyclesAreCut() {
        Json.requireShape(Node.class);
        Node tree = new Node("root", List.of(new Node("leaf", List.of(), Optional.empty())), Optional.empty());
        assertEquals("{\"children\":[{\"children\":[],\"name\":\"leaf\"}],\"name\":\"root\"}", Json.encode(tree).text());
        assertEquals(tree, Json.decode(Json.encode(tree), Node.class));
        Ping ping = new Ping(Optional.of(new Pong(Optional.of(new Ping(Optional.empty())))));
        assertEquals("{\"pong\":{\"ping\":{}}}", Json.encode(ping).text());
        assertEquals(ping, Json.decode(Json.encode(ping), Ping.class));
        assertEquals(noForm(Duration.class) + " (at BadPing.pong.d)", rejected(BadPing.class));
        assertEquals(noForm(Duration.class) + " (at BadPong.d)", rejected(BadPong.class));
    }

    @Test
    void whatHasARulePasses() {
        for (Class<?> type : List.of(String.class, int.class, Long.class, EventMeta.class, Requested.class, Target.class,
                Action.class, PartyId.class, InvoiceNo.class, Node.class, RawJson.class)) {
            assertDoesNotThrow(() -> Json.requireShape(type));
        }
    }

    record Fresh(String a, List<Optional<Long>> b) {
    }

    @Test
    @Timeout(10)
    void verdictsFromManyThreads() {
        Threads.race(8, i -> {
            for (int k = 0; k < 200; k++) {
                Json.requireShape(Fresh.class);
                assertEquals(noForm(Duration.class) + " (at Outer.inner.items[].d)",
                        assertThrows(JsonCodecException.class, () -> Json.requireShape(Outer.class)).getMessage());
            }
        });
    }
}
