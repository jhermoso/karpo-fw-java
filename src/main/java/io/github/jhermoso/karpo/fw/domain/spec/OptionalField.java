package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Campo que admite nulo; el accesor devuelve vacío cuando no hay valor. El vacío nunca cumple una comparación. */
public final class OptionalField<T, V> {

    private final String name;
    private final Function<T, Optional<V>> get;

    OptionalField(String name, Function<T, Optional<V>> get) {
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

    /** Selecciona los candidatos con un valor igual a {@code v}. */
    public Spec<T> eq(V v) {
        return new Spec<>(Compare.of(name, Op.EQ, v), c -> get.apply(c).filter(v::equals).isPresent());
    }

    /** Selecciona los candidatos con un valor igual a alguno de {@code vs}. */
    public Spec<T> in(Collection<? extends V> vs) {
        List<Object> values = List.copyOf(vs);
        Set<Object> set = new HashSet<>(values);
        return new Spec<>(Compare.of(name, Op.IN, values), c -> get.apply(c).filter(set::contains).isPresent());
    }
}
