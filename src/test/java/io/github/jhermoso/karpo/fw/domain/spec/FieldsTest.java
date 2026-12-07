package io.github.jhermoso.karpo.fw.domain.spec;

import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.AMOUNT;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.COUPON;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.LINES;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.NUMBER;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.PAID;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.PLACED_AT;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.QTY;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.SKU;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.T0;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.TOTAL;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.purchase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.spec.Fixtures.Line;
import io.github.jhermoso.karpo.fw.domain.spec.Fixtures.Purchase;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FieldsTest {

    static Stream<Arguments> evaluateInMemoryCases() {
        Instant otherZone = OffsetDateTime.of(2026, 5, 1, 13, 0, 0, 0, ZoneOffset.ofHours(1)).toInstant();
        return Stream.of(
            Arguments.of("eq", NUMBER.eq("SO-2026-001"), true),
            Arguments.of("ne", NUMBER.ne("SO-2026-001"), false),
            Arguments.of("in", NUMBER.in(List.of("x", "SO-2026-001")), true),
            Arguments.of("in empty", NUMBER.in(List.of()), false),
            Arguments.of("not in empty", NUMBER.notIn(List.of()), true),
            Arguments.of("starts", NUMBER.startsWith("SO-"), true),
            Arguments.of("ends", NUMBER.endsWith("001"), true),
            Arguments.of("contains case sensitive", NUMBER.contains("so-"), false),
            Arguments.of("contains fold", NUMBER.containsFold("so-"), true),
            Arguments.of("equal fold", NUMBER.equalFold("so-2026-001"), true),
            Arguments.of("gt", TOTAL.gt(100.0), true),
            Arguments.of("le", TOTAL.le(100.0), false),
            Arguments.of("between", TOTAL.between(120.5, 121.0), true),
            Arguments.of("bool", PAID.eq(true), true),
            Arguments.of("optional eq", COUPON.eq("WELCOME"), true),
            Arguments.of("optional null", COUPON.isNull(), false),
            Arguments.of("time after", PLACED_AT.after(T0.minusSeconds(1)), true),
            Arguments.of("time eq other zone", PLACED_AT.eq(otherZone), true),
            Arguments.of("any", LINES.any(QTY.ge(10).and(SKU.startsWith("B"))), true),
            Arguments.of("any nil", LINES.any(), true),
            Arguments.of("none", LINES.none(SKU.eq("A-1")), false),
            Arguments.of("empty", LINES.isEmpty(), false),
            Arguments.of("or", NUMBER.eq("x").or(PAID.eq(true)), true),
            Arguments.of("not", PAID.eq(true).not(), false),
            Arguments.of("double not", PAID.eq(true).not().not(), true),
            Arguments.of("all", Spec.<Purchase>all(), true),
            Arguments.of("none spec", Spec.<Purchase>none(), false),
            Arguments.of("zero spec", Spec.<Purchase>all(), true),
            Arguments.of("custom", Spec.<Purchase>custom("orders.big", o -> o.total() > 100, 100), true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("evaluateInMemoryCases")
    void evaluateInMemory(String name, Spec<Purchase> spec, boolean want) {
        assertEquals(want, spec.isSatisfiedBy(purchase()), () -> Exprs.format(spec.expr()));
    }

    @Test
    void evaluateInMemoryNullOptional() {
        Purchase nullCoupon = purchase().withCoupon(Optional.empty());
        assertTrue(COUPON.isNull().isSatisfiedBy(nullCoupon));
        assertFalse(COUPON.eq("WELCOME").isSatisfiedBy(nullCoupon));
    }

    record Period(Optional<Instant> end) {
    }

    @Test
    void optionalTime() {
        OptionalTimeField<Period> f = Fields.optionalTime("end", Period::end);
        Instant now = Instant.parse("2026-09-27T12:00:00Z");
        Instant past = now.minusSeconds(3600);
        Instant future = now.plusSeconds(3600);
        Period open = new Period(Optional.empty());
        Period ended = new Period(Optional.of(past));
        Period ending = new Period(Optional.of(future));
        Spec<Period> current = f.isNull().or(f.after(now));
        assertTrue(current.isSatisfiedBy(open));
        assertFalse(current.isSatisfiedBy(ended));
        assertTrue(current.isSatisfiedBy(ending));

        assertFalse(f.before(now).isSatisfiedBy(open), "null never matches a comparison");
        assertTrue(f.atOrBefore(past).isSatisfiedBy(ended));
        assertTrue(f.atOrAfter(future).isSatisfiedBy(ending));
        assertTrue(f.isNotNull().isSatisfiedBy(ended));

        // Lo que la prueba de Go no ejecuta: cada operador en sus bordes y sus nodos.
        assertEquals("end", f.name());
        assertFalse(f.isNotNull().isSatisfiedBy(open));
        assertFalse(f.isNull().isSatisfiedBy(ended));
        assertFalse(f.after(past).isSatisfiedBy(ended));
        assertFalse(f.after(now).isSatisfiedBy(open));
        assertTrue(f.before(now).isSatisfiedBy(ended));
        assertFalse(f.before(past).isSatisfiedBy(ended));
        assertFalse(f.atOrBefore(past.minusSeconds(1)).isSatisfiedBy(ended));
        assertFalse(f.atOrBefore(past).isSatisfiedBy(open));
        assertFalse(f.atOrAfter(future.plusSeconds(1)).isSatisfiedBy(ending));
        assertFalse(f.atOrAfter(future).isSatisfiedBy(open));
        assertEquals(new Compare("end", Op.IS_NULL, Optional.empty()), f.isNull().expr());
        assertEquals(new Compare("end", Op.IS_NOT_NULL, Optional.empty()), f.isNotNull().expr());
        assertEquals(new Compare("end", Op.GT, Optional.of(now)), f.after(now).expr());
        assertEquals(new Compare("end", Op.GE, Optional.of(now)), f.atOrAfter(now).expr());
        assertEquals(new Compare("end", Op.LT, Optional.of(now)), f.before(now).expr());
        assertEquals(new Compare("end", Op.LE, Optional.of(now)), f.atOrBefore(now).expr());
    }

    @Test
    void comparableField() {
        assertEquals("paid", PAID.name());
        assertEquals(true, PAID.value(purchase()));
        assertFalse(PAID.eq(false).isSatisfiedBy(purchase()));
        assertTrue(PAID.ne(false).isSatisfiedBy(purchase()));
        assertEquals(new Compare("paid", Op.EQ, Optional.of(true)), PAID.eq(true).expr());
        assertEquals(new Compare("paid", Op.NE, Optional.of(true)), PAID.ne(true).expr());

        assertFalse(NUMBER.in(List.of("x", "y")).isSatisfiedBy(purchase()));
        assertFalse(NUMBER.notIn(List.of("x", "SO-2026-001")).isSatisfiedBy(purchase()));
        assertTrue(NUMBER.notIn(List.of("x")).isSatisfiedBy(purchase()));
        assertEquals(new Compare("number", Op.IN, Optional.of(List.of("a", "b"))), NUMBER.in(List.of("a", "b")).expr());
        assertEquals(new Compare("number", Op.NOT_IN, Optional.of(List.of("a"))), NUMBER.notIn(List.of("a")).expr());
        assertEquals(new Compare("number", Op.IN, Optional.of(List.of())), NUMBER.in(List.of()).expr());
    }

    @Test
    void inCopiesItsValuesAndRejectsNull() {
        List<String> values = new ArrayList<>(List.of("SO-2026-001"));
        Spec<Purchase> in = NUMBER.in(values);
        Spec<Purchase> notIn = NUMBER.notIn(values);
        values.clear();
        assertTrue(in.isSatisfiedBy(purchase()));
        assertFalse(notIn.isSatisfiedBy(purchase()));
        assertThrows(NullPointerException.class, () -> NUMBER.in(Arrays.asList("a", null)));
        assertThrows(NullPointerException.class, () -> NUMBER.eq(null));
    }

    @Test
    void everyFactoryBuildsItsField() {
        // Los campos de Fixtures se crean una vez, al cargar la clase; aquí se crean dentro de la prueba.
        assertEquals("a", Fields.<Purchase, Boolean>comparable("a", Purchase::paid).name());
        assertEquals("b", Fields.<Purchase, Double>ordered("b", Purchase::total).name());
        assertEquals("c", Fields.<Purchase, BigDecimal>orderedBy("c", Purchase::amount, BigDecimal::compareTo).name());
        assertEquals("d", Fields.<Purchase>text("d", Purchase::number).name());
        assertEquals("e", Fields.<Purchase>time("e", Purchase::placedAt).name());
        assertEquals("f", Fields.<Purchase, String>optional("f", Purchase::coupon).name());
        assertEquals("g", Fields.<Purchase, Line>collection("g", Purchase::lines).name());
        assertEquals("h", Fields.<Period>optionalTime("h", Period::end).name());
    }

    @Test
    void fieldFactoriesRejectNull() {
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, Boolean>comparable(null, Purchase::paid));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, Boolean>comparable("paid", null));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, BigDecimal>orderedBy(null, Purchase::amount, BigDecimal::compareTo));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, BigDecimal>orderedBy("a", null, BigDecimal::compareTo));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, BigDecimal>orderedBy("a", Purchase::amount, null));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase>time(null, Purchase::placedAt));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase>time("t", null));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, String>optional(null, Purchase::coupon));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, String>optional("c", null));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, Line>collection(null, Purchase::lines));
        assertThrows(NullPointerException.class, () -> Fields.<Purchase, Line>collection("l", null));
        assertThrows(NullPointerException.class, () -> Fields.<Period>optionalTime(null, Period::end));
        assertThrows(NullPointerException.class, () -> Fields.<Period>optionalTime("end", null));
    }

    @Test
    void orderedField() {
        assertEquals("total", TOTAL.name());
        assertFalse(TOTAL.gt(120.5).isSatisfiedBy(purchase()));
        assertTrue(TOTAL.ge(120.5).isSatisfiedBy(purchase()));
        assertFalse(TOTAL.ge(120.6).isSatisfiedBy(purchase()));
        assertTrue(TOTAL.lt(120.6).isSatisfiedBy(purchase()));
        assertFalse(TOTAL.lt(120.5).isSatisfiedBy(purchase()));
        assertTrue(TOTAL.le(120.5).isSatisfiedBy(purchase()));
        assertTrue(TOTAL.between(120.0, 120.5).isSatisfiedBy(purchase()));
        assertFalse(TOTAL.between(120.6, 130.0).isSatisfiedBy(purchase()));
        assertFalse(TOTAL.between(100.0, 120.4).isSatisfiedBy(purchase()));
        assertEquals(new Compare("total", Op.GT, Optional.of(1.0)), TOTAL.gt(1.0).expr());
        assertEquals(new Compare("total", Op.GE, Optional.of(1.0)), TOTAL.ge(1.0).expr());
        assertEquals(new Compare("total", Op.LT, Optional.of(1.0)), TOTAL.lt(1.0).expr());
        assertEquals(new Compare("total", Op.LE, Optional.of(1.0)), TOTAL.le(1.0).expr());
        assertEquals("(total >= 1.0 AND total <= 2.0)", Exprs.format(TOTAL.between(1.0, 2.0).expr()));
    }

    @Test
    void compareFieldUsesTheComparatorForEveryOperation() {
        Purchase o = purchase();
        assertEquals("amount", AMOUNT.name());
        // La igualdad es comparador == 0: 10.5 y 10.50 son iguales (con equals no lo serían).
        assertTrue(AMOUNT.eq(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertFalse(AMOUNT.eq(new BigDecimal("10.51")).isSatisfiedBy(o));
        assertFalse(AMOUNT.ne(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertTrue(AMOUNT.ne(new BigDecimal("10.51")).isSatisfiedBy(o));
        assertTrue(AMOUNT.gt(new BigDecimal("10.49")).isSatisfiedBy(o));
        assertFalse(AMOUNT.gt(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertTrue(AMOUNT.ge(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertFalse(AMOUNT.ge(new BigDecimal("10.51")).isSatisfiedBy(o));
        assertTrue(AMOUNT.lt(new BigDecimal("10.51")).isSatisfiedBy(o));
        assertFalse(AMOUNT.lt(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertTrue(AMOUNT.le(new BigDecimal("10.5")).isSatisfiedBy(o));
        assertFalse(AMOUNT.le(new BigDecimal("10.49")).isSatisfiedBy(o));
        assertTrue(AMOUNT.between(new BigDecimal("10.5"), new BigDecimal("10.5")).isSatisfiedBy(o));
        assertFalse(AMOUNT.between(new BigDecimal("10.51"), new BigDecimal("11")).isSatisfiedBy(o));
        assertFalse(AMOUNT.between(new BigDecimal("1"), new BigDecimal("10.49")).isSatisfiedBy(o));

        BigDecimal v = new BigDecimal("1");
        assertEquals(new Compare("amount", Op.EQ, Optional.of(v)), AMOUNT.eq(v).expr());
        assertEquals(new Compare("amount", Op.NE, Optional.of(v)), AMOUNT.ne(v).expr());
        assertEquals(new Compare("amount", Op.GT, Optional.of(v)), AMOUNT.gt(v).expr());
        assertEquals(new Compare("amount", Op.GE, Optional.of(v)), AMOUNT.ge(v).expr());
        assertEquals(new Compare("amount", Op.LT, Optional.of(v)), AMOUNT.lt(v).expr());
        assertEquals(new Compare("amount", Op.LE, Optional.of(v)), AMOUNT.le(v).expr());

        Purchase small = purchase().withAmount("1");
        Purchase big = purchase().withAmount("2.0");
        assertTrue(AMOUNT.asc().compare(small, big) < 0);
        assertTrue(AMOUNT.desc().compare(small, big) > 0);
        assertEquals(0, AMOUNT.asc().compare(big, purchase().withAmount("2")));
        assertEquals("amount", AMOUNT.asc().field());
        assertFalse(AMOUNT.asc().desc());
        assertTrue(AMOUNT.desc().desc());
    }

    @Test
    void textField() {
        Purchase o = purchase();
        assertEquals("number", NUMBER.name());
        assertTrue(NUMBER.contains("2026").isSatisfiedBy(o));
        assertFalse(NUMBER.startsWith("O-").isSatisfiedBy(o));
        assertFalse(NUMBER.endsWith("00").isSatisfiedBy(o));
        assertFalse(NUMBER.equalFold("so-2026-002").isSatisfiedBy(o));
        assertFalse(NUMBER.containsFold("xx").isSatisfiedBy(o));
        assertTrue(NUMBER.containsFold("SO-2026").isSatisfiedBy(new Purchase("so-2026-001", 1)));
        assertEquals(new Compare("number", Op.CONTAINS, Optional.of("a")), NUMBER.contains("a").expr());
        assertEquals(new Compare("number", Op.STARTS_WITH, Optional.of("a")), NUMBER.startsWith("a").expr());
        assertEquals(new Compare("number", Op.ENDS_WITH, Optional.of("a")), NUMBER.endsWith("a").expr());
        assertEquals(new Compare("number", Op.EQUAL_FOLD, Optional.of("A")), NUMBER.equalFold("A").expr());
        assertEquals(new Compare("number", Op.CONTAINS_FOLD, Optional.of("A")), NUMBER.containsFold("A").expr());
    }

    @Test
    void textFieldFoldsLikeGo() {
        // ϴ y ϑ se pliegan juntas; la İ turca y la i, no.
        assertTrue(NUMBER.equalFold("ϑ").isSatisfiedBy(new Purchase("ϴ", 1)));
        assertFalse(NUMBER.equalFold("i").isSatisfiedBy(new Purchase("İ", 1)));
        // containsFold pasa los dos lados por ToLower, donde İ sí da i.
        assertTrue(NUMBER.containsFold("i").isSatisfiedBy(new Purchase("İ", 1)));
    }

    @Test
    void textFieldOrdersByCodePoint() {
        Purchase tilde = new Purchase("～", 1);
        Purchase emoji = new Purchase("😀", 1);
        assertTrue(NUMBER.asc().compare(tilde, emoji) < 0);
        assertTrue(NUMBER.lt("😀").isSatisfiedBy(tilde));
        assertTrue(NUMBER.gt("～").isSatisfiedBy(emoji));
    }

    @Test
    void timeField() {
        Purchase o = purchase();
        assertEquals("placed_at", PLACED_AT.name());
        assertFalse(PLACED_AT.eq(T0.plusSeconds(1)).isSatisfiedBy(o));
        assertFalse(PLACED_AT.after(T0).isSatisfiedBy(o));
        assertTrue(PLACED_AT.atOrAfter(T0).isSatisfiedBy(o));
        assertFalse(PLACED_AT.atOrAfter(T0.plusSeconds(1)).isSatisfiedBy(o));
        assertTrue(PLACED_AT.before(T0.plusSeconds(1)).isSatisfiedBy(o));
        assertFalse(PLACED_AT.before(T0).isSatisfiedBy(o));
        assertTrue(PLACED_AT.atOrBefore(T0).isSatisfiedBy(o));
        assertFalse(PLACED_AT.atOrBefore(T0.minusSeconds(1)).isSatisfiedBy(o));
        assertTrue(PLACED_AT.between(T0, T0).isSatisfiedBy(o));
        assertFalse(PLACED_AT.between(T0.plusSeconds(1), T0.plusSeconds(2)).isSatisfiedBy(o));
        assertFalse(PLACED_AT.between(T0.minusSeconds(2), T0.minusSeconds(1)).isSatisfiedBy(o));
        assertEquals(new Compare("placed_at", Op.EQ, Optional.of(T0)), PLACED_AT.eq(T0).expr());
        assertEquals(new Compare("placed_at", Op.GT, Optional.of(T0)), PLACED_AT.after(T0).expr());
        assertEquals(new Compare("placed_at", Op.GE, Optional.of(T0)), PLACED_AT.atOrAfter(T0).expr());
        assertEquals(new Compare("placed_at", Op.LT, Optional.of(T0)), PLACED_AT.before(T0).expr());
        assertEquals(new Compare("placed_at", Op.LE, Optional.of(T0)), PLACED_AT.atOrBefore(T0).expr());

        Purchase later = purchase().withPlacedAt(T0.plusSeconds(60));
        assertTrue(PLACED_AT.asc().compare(o, later) < 0);
        assertTrue(PLACED_AT.desc().compare(o, later) > 0);
        assertEquals("placed_at", PLACED_AT.desc().field());
        assertTrue(PLACED_AT.desc().desc());
    }

    @Test
    void optionalField() {
        Purchase o = purchase();
        Purchase without = o.withCoupon(Optional.empty());
        assertEquals("coupon", COUPON.name());
        assertTrue(COUPON.isNotNull().isSatisfiedBy(o));
        assertFalse(COUPON.isNotNull().isSatisfiedBy(without));
        assertFalse(COUPON.eq("OTHER").isSatisfiedBy(o));
        assertTrue(COUPON.in(List.of("x", "WELCOME")).isSatisfiedBy(o));
        assertFalse(COUPON.in(List.of("x")).isSatisfiedBy(o));
        assertFalse(COUPON.in(List.of("x", "WELCOME")).isSatisfiedBy(without));
        assertFalse(COUPON.in(List.of()).isSatisfiedBy(o));
        assertEquals(new Compare("coupon", Op.IS_NULL, Optional.empty()), COUPON.isNull().expr());
        assertEquals(new Compare("coupon", Op.IS_NOT_NULL, Optional.empty()), COUPON.isNotNull().expr());
        assertEquals(new Compare("coupon", Op.EQ, Optional.of("a")), COUPON.eq("a").expr());
        assertEquals(new Compare("coupon", Op.IN, Optional.of(List.of("a"))), COUPON.in(List.of("a")).expr());
    }

    @Test
    void collectionField() {
        Purchase o = purchase();
        Purchase empty = o.withLines(List.of());
        assertEquals("lines", LINES.name());
        assertFalse(LINES.any().isSatisfiedBy(empty));
        assertFalse(LINES.any(SKU.eq("Z")).isSatisfiedBy(o));
        assertTrue(LINES.none().isSatisfiedBy(empty));
        assertFalse(LINES.none().isSatisfiedBy(o));
        assertTrue(LINES.isEmpty().isSatisfiedBy(empty));
        assertTrue(LINES.none(SKU.eq("Z")).isSatisfiedBy(o));
        assertEquals(new AnyExpr("lines", new Const(true)), LINES.any().expr());
        assertEquals(new NotExpr(new AnyExpr("lines", new Const(true))), LINES.isEmpty().expr());
        assertEquals(new NotExpr(new AnyExpr("lines", new Const(true))), LINES.none().expr());
        assertEquals(new NotExpr(new AnyExpr("lines", new Compare("sku", Op.EQ, Optional.of("Z")))),
            LINES.none(SKU.eq("Z")).expr());
    }

    @Test
    void lineFieldsReadTheirValues() {
        assertEquals(2, QTY.value(new Line("A-1", 2)));
        assertEquals("A-1", SKU.value(new Line("A-1", 2)));
    }
}
