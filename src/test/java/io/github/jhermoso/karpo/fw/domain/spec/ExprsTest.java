package io.github.jhermoso.karpo.fw.domain.spec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ExprsTest {

    private static Compare eq(String field, Object value) {
        return new Compare(field, Op.EQ, Optional.of(value));
    }

    @Test
    void formatOfEveryNode() {
        assertEquals("TRUE", Exprs.format(new Const(true)));
        assertEquals("FALSE", Exprs.format(new Const(false)));
        assertEquals("a = 1", Exprs.format(eq("a", 1)));
        assertEquals("a IS NULL", Exprs.format(new Compare("a", Op.IS_NULL, Optional.empty())));
        assertEquals("a IS NOT NULL", Exprs.format(new Compare("a", Op.IS_NOT_NULL, Optional.empty())));
        assertEquals("TRUE", Exprs.format(new AndExpr(List.of())));
        assertEquals("FALSE", Exprs.format(new OrExpr(List.of())));
        assertEquals("(a = 1)", Exprs.format(new AndExpr(List.of(eq("a", 1)))));
        assertEquals("(a = 1 AND b = 2 AND c = 3)", Exprs.format(new AndExpr(List.of(eq("a", 1), eq("b", 2), eq("c", 3)))));
        assertEquals("(a = 1 OR b = 2)", Exprs.format(new OrExpr(List.of(eq("a", 1), eq("b", 2)))));
        assertEquals("NOT (a = 1)", Exprs.format(new NotExpr(eq("a", 1))));
        assertEquals("ANY lines (qty = 1)", Exprs.format(new AnyExpr("lines", eq("qty", 1))));
        assertEquals("orders.big[100, \"x\"]", Exprs.format(new CustomExpr("orders.big", List.of(100, "x"))));
        assertEquals("plain[]", Exprs.format(new CustomExpr("plain", List.of())));
    }

    @Test
    void formatOfEveryKindOfValue() {
        assertEquals("a = \"say \\\"hi\\\"\\n\"", Exprs.format(eq("a", "say \"hi\"\n")));
        assertEquals("a = true", Exprs.format(eq("a", true)));
        assertEquals("a = 42", Exprs.format(eq("a", 42L)));
        assertEquals("a = 1.5", Exprs.format(eq("a", 1.5)));
        // BigDecimal sin exponente: 1E+3 se escribe 1000.
        assertEquals("a = 1000", Exprs.format(eq("a", new BigDecimal("1E+3"))));
        assertEquals("a IN [\"x\", 2, 1000]",
            Exprs.format(new Compare("a", Op.IN, Optional.of(List.of("x", 2, new BigDecimal("1E+3"))))));
        assertEquals("a NOT IN []", Exprs.format(new Compare("a", Op.NOT_IN, Optional.of(List.of()))));
        assertEquals("a > 2026-05-01T12:00:00Z",
            Exprs.format(new Compare("a", Op.GT, Optional.of(Instant.parse("2026-05-01T12:00:00Z")))));
    }

    @Test
    void opTexts() {
        List<String> texts = Arrays.stream(Op.values()).map(Op::text).toList();
        assertEquals(List.of("=", "<>", ">", ">=", "<", "<=", "IN", "NOT IN", "IS NULL", "IS NOT NULL", "CONTAINS",
            "STARTS WITH", "ENDS WITH", "EQUALS IGNORE CASE", "CONTAINS IGNORE CASE"), texts);
        assertEquals("NOT IN", Op.NOT_IN.toString());
    }

    @Test
    void walkVisitsDepthFirstAndCanSkipChildren() {
        Expr tree = new AndExpr(List.of(
            new OrExpr(List.of(eq("a", 1), new NotExpr(eq("b", 2)))),
            new AnyExpr("lines", eq("c", 3)),
            new CustomExpr("x", List.of()),
            new Const(true)));

        List<String> visited = new ArrayList<>();
        Exprs.walk(tree, e -> visited.add(e.getClass().getSimpleName()));
        assertEquals(List.of("AndExpr", "OrExpr", "Compare", "NotExpr", "Compare", "AnyExpr", "Compare", "CustomExpr", "Const"),
            visited);

        List<String> cut = new ArrayList<>();
        Exprs.walk(tree, e -> {
            cut.add(e.getClass().getSimpleName());
            return !(e instanceof OrExpr) && !(e instanceof AnyExpr);
        });
        assertEquals(List.of("AndExpr", "OrExpr", "AnyExpr", "CustomExpr", "Const"), cut);

        List<Expr> root = new ArrayList<>();
        Exprs.walk(tree, e -> {
            root.add(e);
            return false;
        });
        assertEquals(List.of(tree), root);

        List<String> not = new ArrayList<>();
        Exprs.walk(new NotExpr(new NotExpr(eq("a", 1))), e -> {
            not.add(e.getClass().getSimpleName());
            return not.size() < 2;
        });
        assertEquals(List.of("NotExpr", "NotExpr"), not);
    }

    @Test
    void compareRejectsAValueIncoherentWithItsOperator() {
        assertEquals("operator IS NULL takes no value",
            assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.IS_NULL, Optional.of(1))).getMessage());
        assertEquals("operator = requires a value",
            assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.EQ, Optional.empty())).getMessage());
        assertEquals("operator IN requires a collection of values",
            assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.IN, Optional.of(1))).getMessage());
        assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.IS_NOT_NULL, Optional.of(1)));
        assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.EQ, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.IN, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.IN, Optional.of("not a list")));
        assertThrows(IllegalArgumentException.class, () -> new Compare("a", Op.NOT_IN, Optional.of(1)));
    }

    @Test
    void compareCopiesTheValuesOfInAndNotIn() {
        List<Object> values = new ArrayList<>(List.of(1, 2));
        Compare in = new Compare("a", Op.IN, Optional.of(values));
        Compare notIn = new Compare("a", Op.NOT_IN, Optional.of(values));
        values.clear();
        assertEquals(Optional.of(List.of(1, 2)), in.value());
        assertEquals(Optional.of(List.of(1, 2)), notIn.value());
        // Fuera de IN y NOT_IN el valor se guarda tal cual, aunque sea una lista.
        List<Object> mutable = new ArrayList<>(List.of(1));
        Compare eq = new Compare("a", Op.EQ, Optional.of(mutable));
        mutable.add(2);
        assertEquals(Optional.of(List.of(1, 2)), eq.value());
    }

    @Test
    void nodesRejectNullComponentsAndElements() {
        assertThrows(NullPointerException.class, () -> new Compare(null, Op.EQ, Optional.of(1)));
        assertThrows(NullPointerException.class, () -> new Compare("a", null, Optional.of(1)));
        assertThrows(NullPointerException.class, () -> new Compare("a", Op.EQ, null));
        assertThrows(NullPointerException.class, () -> new Compare("a", Op.IN, Optional.of(Arrays.asList(1, null))));
        assertThrows(NullPointerException.class, () -> new AndExpr(null));
        assertThrows(NullPointerException.class, () -> new AndExpr(Arrays.asList(new Const(true), null)));
        assertThrows(NullPointerException.class, () -> new OrExpr(null));
        assertThrows(NullPointerException.class, () -> new OrExpr(Arrays.asList(new Const(true), null)));
        assertThrows(NullPointerException.class, () -> new NotExpr(null));
        assertThrows(NullPointerException.class, () -> new AnyExpr(null, new Const(true)));
        assertThrows(NullPointerException.class, () -> new AnyExpr("lines", null));
        assertThrows(NullPointerException.class, () -> new CustomExpr(null, List.of()));
        assertThrows(NullPointerException.class, () -> new CustomExpr("x", null));
        assertThrows(NullPointerException.class, () -> new CustomExpr("x", Arrays.asList(1, null)));
        assertThrows(NullPointerException.class, () -> Exprs.format(null));
        assertThrows(NullPointerException.class, () -> Exprs.walk(null, e -> true));
    }

    @Test
    void listNodesAreImmutableCopies() {
        List<Expr> children = new ArrayList<>(List.of(new Const(true)));
        AndExpr and = new AndExpr(children);
        OrExpr or = new OrExpr(children);
        List<Object> args = new ArrayList<>(List.of(1));
        CustomExpr custom = new CustomExpr("x", args);
        children.clear();
        args.clear();
        assertEquals(1, and.exprs().size());
        assertEquals(1, or.exprs().size());
        assertEquals(List.of(1), custom.args());
    }
}
