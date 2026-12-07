package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntPredicate;

/** Campo cuyos valores tienen un orden natural (números, cadenas): añade rangos y ordenación. */
public class OrderedField<T, V> extends Field<T, V> {

    private final Comparator<? super V> comparator;

    OrderedField(String name, Function<T, V> get, Comparator<? super V> comparator) {
        super(name, get);
        this.comparator = Objects.requireNonNull(comparator, "comparator");
    }

    private Spec<T> cmpSpec(Op op, V v, IntPredicate ok) {
        return new Spec<>(Compare.of(name, op, v), c -> ok.test(comparator.compare(get.apply(c), v)));
    }

    /** Selecciona campo &gt; v. */
    public final Spec<T> gt(V v) {
        return cmpSpec(Op.GT, v, r -> r > 0);
    }

    /** Selecciona campo &gt;= v. */
    public final Spec<T> ge(V v) {
        return cmpSpec(Op.GE, v, r -> r >= 0);
    }

    /** Selecciona campo &lt; v. */
    public final Spec<T> lt(V v) {
        return cmpSpec(Op.LT, v, r -> r < 0);
    }

    /** Selecciona campo &lt;= v. */
    public final Spec<T> le(V v) {
        return cmpSpec(Op.LE, v, r -> r <= 0);
    }

    /** Selecciona lo &lt;= campo &lt;= hi. */
    public final Spec<T> between(V lo, V hi) {
        return ge(lo).and(le(hi));
    }

    /** Ordena ascendentemente por este campo. */
    public final Order<T> asc() {
        return new Order<>(name, false, (a, b) -> comparator.compare(get.apply(a), get.apply(b)));
    }

    /** Ordena descendentemente por este campo. */
    public final Order<T> desc() {
        return asc().descending();
    }
}
