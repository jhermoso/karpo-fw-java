package io.github.jhermoso.karpo.fw.domain.spec;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** El pedido de prueba de spec_test.go (allí {@code order}) y sus campos tipados. */
final class Fixtures {

    private Fixtures() {
    }

    record Line(String sku, int qty) {
    }

    record Purchase(String number, double total, boolean paid, Optional<String> coupon, Instant placedAt,
                    List<Line> lines, BigDecimal amount) {

        Purchase(String number, double total) {
            this(number, total, false, Optional.empty(), Instant.EPOCH, List.of(), BigDecimal.ZERO);
        }

        Purchase withCoupon(Optional<String> c) {
            return new Purchase(number, total, paid, c, placedAt, lines, amount);
        }

        Purchase withAmount(String a) {
            return new Purchase(number, total, paid, coupon, placedAt, lines, new BigDecimal(a));
        }

        Purchase withLines(List<Line> l) {
            return new Purchase(number, total, paid, coupon, placedAt, l, amount);
        }

        Purchase withPlacedAt(Instant t) {
            return new Purchase(number, total, paid, coupon, t, lines, amount);
        }
    }

    static final TextField<Purchase> NUMBER = Fields.text("number", Purchase::number);
    static final OrderedField<Purchase, Double> TOTAL = Fields.ordered("total", Purchase::total);
    static final Field<Purchase, Boolean> PAID = Fields.comparable("paid", Purchase::paid);
    static final OptionalField<Purchase, String> COUPON = Fields.optional("coupon", Purchase::coupon);
    static final TimeField<Purchase> PLACED_AT = Fields.time("placed_at", Purchase::placedAt);
    static final CollectionField<Purchase, Line> LINES = Fields.collection("lines", Purchase::lines);
    static final CompareField<Purchase, BigDecimal> AMOUNT =
        Fields.orderedBy("amount", Purchase::amount, BigDecimal::compareTo);
    static final TextField<Line> SKU = Fields.text("sku", Line::sku);
    static final OrderedField<Line, Integer> QTY = Fields.ordered("qty", Line::qty);

    static final Instant T0 = Instant.parse("2026-05-01T12:00:00Z");

    static Purchase purchase() {
        return new Purchase("SO-2026-001", 120.5, true, Optional.of("WELCOME"), T0,
            List.of(new Line("A-1", 2), new Line("B-7", 10)), new BigDecimal("10.50"));
    }
}
