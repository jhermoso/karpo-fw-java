package io.github.jhermoso.karpo.fw.domain.spec;

import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.NUMBER;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.PLACED_AT;
import static io.github.jhermoso.karpo.fw.domain.spec.Fixtures.TOTAL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.spec.Fixtures.Purchase;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderTest {

    @Test
    void typedComparison() {
        Purchase a = new Purchase("b", 1);
        Purchase b = new Purchase("a", 2);
        List<Order<Purchase>> orders = List.of(TOTAL.desc(), NUMBER.asc());
        assertTrue(Order.compareAll(orders, a, b) > 0, "desc total must put b first");

        Order<Purchase> o = PLACED_AT.asc();
        assertEquals("placed_at", o.field());
        assertFalse(o.desc());
    }

    @Test
    void compareAllFallsThroughToTheNextOrder() {
        Purchase a = new Purchase("b", 1);
        Purchase b = new Purchase("a", 1);
        List<Order<Purchase>> orders = List.of(TOTAL.desc(), NUMBER.asc());
        assertTrue(Order.compareAll(orders, a, b) > 0);
        assertTrue(Order.compareAll(orders, b, a) < 0);
        assertEquals(0, Order.compareAll(orders, a, a));
        assertEquals(0, Order.compareAll(List.of(), a, b));
    }

    @Test
    void ascAndDesc() {
        Purchase low = new Purchase("a", 1);
        Purchase high = new Purchase("b", 2);
        assertTrue(TOTAL.asc().compare(low, high) < 0);
        assertTrue(TOTAL.desc().compare(low, high) > 0);
        assertEquals(0, TOTAL.asc().compare(low, low));
        assertEquals("total", TOTAL.desc().field());
        assertTrue(TOTAL.desc().desc());
        assertFalse(TOTAL.asc().desc());
    }

    @Test
    void ofWithoutComparatorNeverDistinguishes() {
        Order<Purchase> o = Order.of("total", true);
        assertEquals("total", o.field());
        assertTrue(o.desc());
        assertEquals(0, o.compare(new Purchase("a", 1), new Purchase("b", 2)));
        assertFalse(Order.<Purchase>of("total", false).desc());
        assertThrows(NullPointerException.class, () -> Order.of(null, false));
    }
}
