package io.github.jhermoso.karpo.fw.domain.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.TagSet;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FieldChangeTest {

    private static FieldChange change(String field, Object oldValue, Object newValue) {
        return new FieldChange(field, Optional.ofNullable(oldValue), Optional.ofNullable(newValue));
    }

    private static Map<String, Object> with(String key, Object value) {
        Map<String, Object> m = new HashMap<>();
        m.put(key, value);
        return m;
    }

    @Test
    void diff() {
        Contract c = Samples.contract();
        c.amount = Money.of("10.0", "EUR");
        Map<String, Object> before = c.auditSnapshot();
        c.amount = Money.of("10.00", "EUR"); // numéricamente igual: no es un cambio
        c.activation.deactivate();
        c.tags = TagSet.of("vip");
        Snapshotter snapshotter = c;
        assertEquals(
                List.of(change("active", true, false), change("tags", "", "vip")),
                FieldChange.diff(before, snapshotter.auditSnapshot()));

        assertEquals(List.of(change("a", null, 1)), FieldChange.diff(Map.of(), Map.of("a", 1)), "creation");
        assertEquals(List.of(change("a", 1, null)), FieldChange.diff(Map.of("a", 1), Map.of()), "deletion");
        assertEquals(List.of(), FieldChange.diff(Map.of("a", 1), Map.of("a", 1)));
    }

    @Test
    void changesAreSortedByFieldInCodePointOrder() {
        Map<String, Object> after = Map.of("b", 1, "a", 1, "Z", 1, "ａ", 1, "😀", 1);
        Map<String, Object> before = Map.of("c", 1, "B", 1);
        List<String> fields = FieldChange.diff(before, after).stream().map(FieldChange::field).toList();
        assertEquals(List.of("B", "Z", "a", "b", "c", "ａ", "😀"), fields);
    }

    @Test
    void aNullValueIsTheAbsenceOfAValue() {
        assertEquals(List.of(change("a", 1, null)), FieldChange.diff(Map.of("a", 1), with("a", null)));
        assertEquals(List.of(change("a", null, 1)), FieldChange.diff(with("a", null), Map.of("a", 1)));
        assertEquals(List.of(), FieldChange.diff(with("a", null), with("a", null)));
        assertEquals(List.of(change("a", null, null)), FieldChange.diff(Map.of(), with("a", null)),
                "a new key is a change even without a value");
        assertEquals(List.of(change("a", null, null)), FieldChange.diff(with("a", null), Map.of()));
    }

    @Test
    void equalValueComparesDecimalsByNumber() {
        assertEquals(List.of(), FieldChange.diff(
                Map.of("d", new BigDecimal("10.0")), Map.of("d", new BigDecimal("10.00"))));
        assertEquals(List.of(), FieldChange.diff(
                Map.of("m", Money.of("10.0", "EUR")), Map.of("m", Money.of("10.00", "EUR"))));
        assertFalse(FieldChange.equalValue(new BigDecimal("10.0"), new BigDecimal("10.01")));
        assertFalse(FieldChange.equalValue(new BigDecimal("10"), "10"));
        assertFalse(FieldChange.equalValue("10", new BigDecimal("10")));
    }

    @Test
    void equalValueComparesTheRestWithEquals() {
        assertTrue(FieldChange.equalValue(null, null));
        assertFalse(FieldChange.equalValue(null, 1));
        assertFalse(FieldChange.equalValue(1, null));
        assertTrue(FieldChange.equalValue(new int[] {1, 2}, new int[] {1, 2}), "arrays compare by content");
        assertFalse(FieldChange.equalValue(new int[] {1, 2}, new int[] {1, 3}));
        assertTrue(FieldChange.equalValue(new String[] {"a"}, new String[] {"a"}));
        assertEquals(List.of(), FieldChange.diff(Map.of("x", new int[] {1}), Map.of("x", new int[] {1})));
        assertFalse(FieldChange.equalValue(1, 1L), "1 and 1L are different values");
        assertEquals(List.of(change("n", 1, 1L)), FieldChange.diff(Map.of("n", 1), Map.of("n", 1L)));
        // En Go, fmt.Sprint da «[1]» para las dos listas y no habría cambio.
        assertEquals(1, FieldChange.diff(Map.of("l", List.of(1)), Map.of("l", List.of("1"))).size());
    }

    @Test
    void rejectsNulls() {
        assertThrows(NullPointerException.class, () -> FieldChange.diff(null, Map.of()));
        assertThrows(NullPointerException.class, () -> FieldChange.diff(Map.of("a", 1), null));
        Optional<Object> none = Optional.empty();
        assertThrows(NullPointerException.class, () -> new FieldChange(null, none, none));
        assertThrows(NullPointerException.class, () -> new FieldChange("a", null, none));
        assertThrows(NullPointerException.class, () -> new FieldChange("a", none, null));
        List<FieldChange> changes = FieldChange.diff(Map.of(), Map.of("a", 1));
        assertThrows(UnsupportedOperationException.class, () -> changes.add(change("b", 1, 2)));
    }
}
