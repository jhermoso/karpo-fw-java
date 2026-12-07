package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Atributo tipado y comparable de {@code T} con un nombre lógico. El accesor da la semántica en
 * memoria; el nombre es lo que los adaptadores traducen al almacenamiento. Los valores deben ser
 * primitivos envueltos, cadenas, identificadores tipados o enumerados: la igualdad es
 * {@link Objects#equals}.
 *
 * <p>Para {@code BigDecimal} se usa {@link Fields#orderedBy} con
 * {@code Comparator.naturalOrder()}, cuya igualdad es {@code compareTo == 0}; aquí
 * {@code 10.0} y {@code 10.00} serían distintos.
 */
public class Field<T, V> {

    final String name;
    final Function<T, V> get;

    Field(String name, Function<T, V> get) {
        this.name = Objects.requireNonNull(name, "name");
        this.get = Objects.requireNonNull(get, "get");
    }

    /** El nombre lógico del campo. */
    public final String name() {
        return name;
    }

    /** El valor del campo en {@code candidate}. */
    public final V value(T candidate) {
        return get.apply(candidate);
    }

    /** Selecciona los candidatos cuyo campo es igual a {@code v}. */
    public final Spec<T> eq(V v) {
        return new Spec<>(Compare.of(name, Op.EQ, v), c -> Objects.equals(get.apply(c), v));
    }

    /** Selecciona los candidatos cuyo campo es distinto de {@code v}. */
    public final Spec<T> ne(V v) {
        return new Spec<>(Compare.of(name, Op.NE, v), c -> !Objects.equals(get.apply(c), v));
    }

    /** Selecciona los candidatos cuyo campo es igual a alguno de {@code vs} (sin valores: ninguno). */
    public final Spec<T> in(Collection<? extends V> vs) {
        List<Object> values = List.copyOf(vs);
        Set<Object> set = new HashSet<>(values);
        return new Spec<>(Compare.of(name, Op.IN, values), c -> set.contains(get.apply(c)));
    }

    /** Selecciona los candidatos cuyo campo no es igual a ninguno de {@code vs} (sin valores: todos). */
    public final Spec<T> notIn(Collection<? extends V> vs) {
        List<Object> values = List.copyOf(vs);
        Set<Object> set = new HashSet<>(values);
        return new Spec<>(Compare.of(name, Op.NOT_IN, values), c -> !set.contains(get.apply(c)));
    }
}
