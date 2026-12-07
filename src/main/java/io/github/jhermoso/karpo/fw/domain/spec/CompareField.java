package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * Campo ordenado cuyos valores definen su orden total con un comparador en lugar de con su orden
 * natural (decimales, fechas civiles, importes...). La igualdad es {@code compare(a, b) == 0}, no
 * {@code equals}.
 */
public final class CompareField<T, V> {

    private final String name;
    private final Function<T, V> get;
    private final Comparator<? super V> comparator;

    CompareField(String name, Function<T, V> get, Comparator<? super V> comparator) {
        this.name = Objects.requireNonNull(name, "name");
        this.get = Objects.requireNonNull(get, "get");
        this.comparator = Objects.requireNonNull(comparator, "comparator");
    }

    /** El nombre lógico del campo. */
    public String name() {
        return name;
    }

    private Spec<T> spec(Op op, V v, IntPredicate ok) {
        return new Spec<>(Compare.of(name, op, v), c -> ok.test(comparator.compare(get.apply(c), v)));
    }

    /** Selecciona los valores iguales a {@code v} según el comparador. */
    public Spec<T> eq(V v) {
        return spec(Op.EQ, v, r -> r == 0);
    }

    /** Selecciona los valores distintos de {@code v} según el comparador. */
    public Spec<T> ne(V v) {
        return spec(Op.NE, v, r -> r != 0);
    }

    /** Selecciona campo &gt; v. */
    public Spec<T> gt(V v) {
        return spec(Op.GT, v, r -> r > 0);
    }

    /** Selecciona campo &gt;= v. */
    public Spec<T> ge(V v) {
        return spec(Op.GE, v, r -> r >= 0);
    }

    /** Selecciona campo &lt; v. */
    public Spec<T> lt(V v) {
        return spec(Op.LT, v, r -> r < 0);
    }

    /** Selecciona campo &lt;= v. */
    public Spec<T> le(V v) {
        return spec(Op.LE, v, r -> r <= 0);
    }

    /** Selecciona lo &lt;= campo &lt;= hi. */
    public Spec<T> between(V lo, V hi) {
        return ge(lo).and(le(hi));
    }

    /** Ordena ascendentemente por este campo. */
    public Order<T> asc() {
        return new Order<>(name, false, (a, b) -> comparator.compare(get.apply(a), get.apply(b)));
    }

    /** Ordena descendentemente por este campo. */
    public Order<T> desc() {
        return asc().descending();
    }
}
