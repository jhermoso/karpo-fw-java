package io.github.jhermoso.karpo.fw.domain.spec;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntPredicate;

/** Campo cuyo valor es un instante. */
public final class TimeField<T> {

    private final String name;
    private final Function<T, Instant> get;

    TimeField(String name, Function<T, Instant> get) {
        this.name = Objects.requireNonNull(name, "name");
        this.get = Objects.requireNonNull(get, "get");
    }

    /** El nombre lógico del campo. */
    public String name() {
        return name;
    }

    private Spec<T> timeSpec(Op op, Instant t, IntPredicate ok) {
        return new Spec<>(Compare.of(name, op, t), c -> ok.test(get.apply(c).compareTo(t)));
    }

    /** Selecciona el mismo instante. */
    public Spec<T> eq(Instant t) {
        return timeSpec(Op.EQ, t, r -> r == 0);
    }

    /** Selecciona los instantes estrictamente posteriores a {@code t}. */
    public Spec<T> after(Instant t) {
        return timeSpec(Op.GT, t, r -> r > 0);
    }

    /** Selecciona los instantes iguales o posteriores a {@code t}. */
    public Spec<T> atOrAfter(Instant t) {
        return timeSpec(Op.GE, t, r -> r >= 0);
    }

    /** Selecciona los instantes estrictamente anteriores a {@code t}. */
    public Spec<T> before(Instant t) {
        return timeSpec(Op.LT, t, r -> r < 0);
    }

    /** Selecciona los instantes iguales o anteriores a {@code t}. */
    public Spec<T> atOrBefore(Instant t) {
        return timeSpec(Op.LE, t, r -> r <= 0);
    }

    /** Selecciona from &lt;= instante &lt;= to. */
    public Spec<T> between(Instant from, Instant to) {
        return atOrAfter(from).and(atOrBefore(to));
    }

    /** Ordena ascendentemente por este campo. */
    public Order<T> asc() {
        return new Order<>(name, false, (a, b) -> get.apply(a).compareTo(get.apply(b)));
    }

    /** Ordena descendentemente por este campo. */
    public Order<T> desc() {
        return asc().descending();
    }
}
