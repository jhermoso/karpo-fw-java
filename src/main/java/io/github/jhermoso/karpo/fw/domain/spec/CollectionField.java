package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;

/** Colección hija del agregado (entidades hijas u objetos de valor). */
public final class CollectionField<T, C> {

    private final String name;
    private final Function<T, ? extends Collection<C>> get;

    CollectionField(String name, Function<T, ? extends Collection<C>> get) {
        this.name = Objects.requireNonNull(name, "name");
        this.get = Objects.requireNonNull(get, "get");
    }

    /** El nombre lógico de la colección. */
    public String name() {
        return name;
    }

    /** Selecciona los candidatos cuya colección no está vacía. */
    public Spec<T> any() {
        return any(Spec.all());
    }

    /** Selecciona los candidatos con al menos un elemento que cumple {@code where}. */
    public Spec<T> any(Specification<C> where) {
        Spec<C> inner = Spec.from(where);
        return new Spec<>(new AnyExpr(name, inner.expr()), c -> {
            for (C el : get.apply(c)) {
                if (inner.isSatisfiedBy(el)) {
                    return true;
                }
            }
            return false;
        });
    }

    /** Selecciona los candidatos cuya colección está vacía (igual que {@link #isEmpty()}). */
    public Spec<T> none() {
        return Spec.not(any());
    }

    /** Selecciona los candidatos sin ningún elemento que cumpla {@code where}. */
    public Spec<T> none(Specification<C> where) {
        return Spec.not(any(where));
    }

    /** Selecciona los candidatos con la colección vacía. */
    public Spec<T> isEmpty() {
        return none();
    }
}
