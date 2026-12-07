package io.github.jhermoso.karpo.fw.domain.spec;

import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.COUPON;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.LINES;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.NUMBER;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.PAID;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.QTY;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.SKU;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.TOTAL;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.purchase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.spec.Fixtures.Purchase;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpecTest {

    @Test
    void compositionBuildsFlatTranslatableTrees() {
        Spec<Purchase> s = Spec.allOf(PAID.eq(true), Spec.allOf(TOTAL.gt(10.0), NUMBER.startsWith("SO")), Spec.all());
        AndExpr and = assertInstanceOf(AndExpr.class, s.expr(), () -> Exprs.format(s.expr()));
        assertEquals(3, and.exprs().size(), "expected flattened AND with 3 children");

        assertEquals(new Const(false), Spec.allOf(PAID.eq(true), Spec.<Purchase>none()).expr(),
            "AND with FALSE must fold to FALSE");
        assertEquals(new Const(true), Spec.anyOf(PAID.eq(true), Spec.<Purchase>all()).expr(),
            "OR with TRUE must fold to TRUE");
        assertInstanceOf(Compare.class, PAID.eq(true).not().not().expr(), "double negation must cancel");

        AnyExpr any = assertInstanceOf(AnyExpr.class, LINES.any(QTY.gt(1)).expr());
        assertEquals("lines", any.collection());
        assertEquals("qty", assertInstanceOf(Compare.class, any.where()).field());

        List<String> fields = new ArrayList<>();
        Exprs.walk(s.or(LINES.any(SKU.eq("x"))).expr(), e -> {
            if (e instanceof Compare c) {
                fields.add(c.field());
            }
            return true;
        });
        assertEquals(List.of("paid", "total", "number", "sku"), fields);

        assertEquals("(paid = true AND coupon IS NULL)", Exprs.format(PAID.eq(true).and(COUPON.isNull()).expr()));
    }

    @Test
    void ofBuildsFromExpressionAndPredicate() {
        Expr expr = new Compare("x", Op.EQ, Optional.of(1));
        Spec<Purchase> s = Spec.of(expr, o -> o.total() == 1.0);
        assertSame(expr, s.expr());
        assertTrue(s.isSatisfiedBy(new Purchase("a", 1)));
        assertFalse(s.isSatisfiedBy(new Purchase("a", 2)));
        assertThrows(NullPointerException.class, () -> Spec.<Purchase>of(null, o -> true));
        assertThrows(NullPointerException.class, () -> Spec.<Purchase>of(expr, null));
    }

    @Test
    void allAndNone() {
        assertEquals(new Const(true), Spec.all().expr());
        assertEquals(new Const(false), Spec.none().expr());
        assertTrue(Spec.all().isSatisfiedBy("x"));
        assertFalse(Spec.none().isSatisfiedBy("x"));
    }

    @Test
    void fromKeepsASpecAndAdaptsAnyOtherSpecification() {
        Spec<Purchase> paid = PAID.eq(true);
        assertSame(paid, Spec.from(paid));

        Specification<Purchase> foreign = new Specification<>() {
            @Override
            public boolean isSatisfiedBy(Purchase candidate) {
                return candidate.total() > 5;
            }

            @Override
            public Expr expr() {
                return new CustomExpr("foreign", List.of());
            }
        };
        Spec<Purchase> adapted = Spec.from(foreign);
        assertEquals(new CustomExpr("foreign", List.of()), adapted.expr());
        assertTrue(adapted.isSatisfiedBy(new Purchase("a", 6)));
        assertFalse(adapted.isSatisfiedBy(new Purchase("a", 5)));
        assertThrows(NullPointerException.class, () -> Spec.from(null));
    }

    @Test
    void customKeepsNameAndArguments() {
        Spec<Purchase> s = Spec.custom("orders.big", o -> o.total() > 100, 100, "x");
        assertEquals(new CustomExpr("orders.big", List.of(100, "x")), s.expr());
        assertFalse(s.isSatisfiedBy(new Purchase("a", 100)));
        assertEquals(new CustomExpr("plain", List.of()), Spec.<Purchase>custom("plain", o -> true).expr());
    }

    @Test
    void andFolding() {
        Spec<Purchase> paid = PAID.eq(true);
        Spec<Purchase> big = TOTAL.gt(100.0);
        assertEquals(new Const(true), Spec.<Purchase>allOf().expr(), "no parts is TRUE");
        assertEquals(new Const(true), Spec.allOf(Spec.<Purchase>all(), Spec.<Purchase>all()).expr());
        assertSame(paid, Spec.allOf(paid), "one part is that part");
        assertSame(paid, Spec.allOf(Spec.all(), paid, Spec.all()), "TRUE is dropped");
        assertSame(paid, paid.and());
        assertEquals(new Const(false), paid.and(Spec.none(), big).expr());

        Spec<Purchase> both = paid.and(big);
        assertEquals(new AndExpr(List.of(paid.expr(), big.expr())), both.expr());
        assertTrue(both.isSatisfiedBy(purchase()));
        assertFalse(both.isSatisfiedBy(new Purchase("a", 500)), "first part fails");
        assertFalse(paid.and(TOTAL.gt(1000.0)).isSatisfiedBy(purchase()), "second part fails");
        // Un OR dentro de un AND no se aplana.
        Spec<Purchase> or = paid.or(big);
        assertEquals(new AndExpr(List.of(or.expr(), paid.expr())), or.and(paid).expr());
    }

    @Test
    void orFolding() {
        Spec<Purchase> paid = PAID.eq(true);
        Spec<Purchase> big = TOTAL.gt(100.0);
        assertEquals(new Const(false), Spec.<Purchase>anyOf().expr(), "no parts is FALSE");
        assertEquals(new Const(false), Spec.anyOf(Spec.<Purchase>none(), Spec.<Purchase>none()).expr());
        assertSame(paid, Spec.anyOf(paid));
        assertSame(paid, Spec.anyOf(Spec.none(), paid, Spec.none()), "FALSE is dropped");
        assertSame(paid, paid.or());
        assertEquals(new Const(true), paid.or(Spec.all(), big).expr());

        Spec<Purchase> either = paid.or(big);
        assertEquals(new OrExpr(List.of(paid.expr(), big.expr())), either.expr());
        assertTrue(either.isSatisfiedBy(new Purchase("a", 500)), "second part holds");
        assertTrue(PAID.eq(false).or(paid).isSatisfiedBy(purchase()));
        assertFalse(either.isSatisfiedBy(new Purchase("a", 1)));
        // Los OR anidados se aplanan; un AND dentro de un OR, no.
        Spec<Purchase> named = NUMBER.eq("x");
        assertEquals(new OrExpr(List.of(paid.expr(), big.expr(), named.expr())), Spec.anyOf(either, named).expr());
        Spec<Purchase> and = paid.and(big);
        assertEquals(new OrExpr(List.of(and.expr(), named.expr())), and.or(named).expr());
    }

    @Test
    void notFolding() {
        Spec<Purchase> paid = PAID.eq(true);
        assertEquals(new Const(false), Spec.not(Spec.<Purchase>all()).expr());
        assertEquals(new Const(true), Spec.not(Spec.<Purchase>none()).expr());
        assertFalse(Spec.<Purchase>all().not().isSatisfiedBy(purchase()));
        assertTrue(Spec.<Purchase>none().not().isSatisfiedBy(purchase()));
        assertEquals(new NotExpr(paid.expr()), paid.not().expr());
        assertEquals(paid.expr(), paid.not().not().expr());
        assertFalse(paid.not().isSatisfiedBy(purchase()));
        assertTrue(paid.not().not().isSatisfiedBy(purchase()));
        assertTrue(PAID.eq(false).not().isSatisfiedBy(purchase()));
        assertEquals(new NotExpr(paid.expr()), Spec.not(paid).expr());
    }

    @Test
    void nullSpecificationsAreRejected() {
        Spec<Purchase> paid = PAID.eq(true);
        assertThrows(NullPointerException.class, () -> Spec.allOf(paid, null));
        assertThrows(NullPointerException.class, () -> Spec.anyOf(paid, null));
        assertThrows(NullPointerException.class, () -> Spec.not(null));
    }
}
