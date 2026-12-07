package io.github.jhermoso.karpo.fw.domain.spec;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * Instante que admite nulo (p. ej. el final de un periodo abierto). Las comparaciones nunca
 * coinciden con un valor vacío, ni en memoria ni en SQL, así que «sigue abierto o termina más
 * tarde» es {@code f.isNull().or(f.after(t))}.
 */
public final class OptionalTimeField<T> {

    private final String name;
    private final Function<T, Optional<Instant>> get;

    OptionalTimeField(String name, Function<T, Optional<Instant>> get) {
        this.name = Objects.requireNonNull(name, "name");
        this.get = Objects.requireNonNull(get, "get");
    }

    /** El nombre lógico del campo. */
    public String name() {
        return name;
    }

    /** Selecciona los candidatos sin valor. */
    public Spec<T> isNull() {
        return new Spec<>(Compare.unary(name, Op.IS_NULL), c -> get.apply(c).isEmpty());
    }

    /** Selecciona los candidatos con valor. */
    public Spec<T> isNotNull() {
        return new Spec<>(Compare.unary(name, Op.IS_NOT_NULL), c -> get.apply(c).isPresent());
    }

    private Spec<T> timeSpec(Op op, Instant t, IntPredicate ok) {
        return new Spec<>(Compare.of(name, op, t),
            c -> get.apply(c).filter(v -> ok.test(v.compareTo(t))).isPresent());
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
}
