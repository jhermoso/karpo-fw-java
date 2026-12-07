package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Criterio de ordenación tipado que se crea a partir de un campo ordenado ({@code asc()} /
 * {@code desc()}). Al estar tipado por {@code T}, una ordenación de un agregado no puede pasarse al
 * repositorio de otro.
 */
public final class Order<T> {

    private final String field;
    private final boolean desc;
    private final Comparator<? super T> comparator;

    Order(String field, boolean desc, Comparator<? super T> comparator) {
        this.field = Objects.requireNonNull(field, "field");
        this.desc = desc;
        this.comparator = comparator;
    }

    /**
     * Criterio sin comparador en memoria: los adaptadores lo traducen por su nombre de campo, y
     * {@link #compare} da siempre 0.
     */
    public static <T> Order<T> of(String field, boolean desc) {
        return new Order<>(field, desc, null);
    }

    /** El nombre lógico del campo que los adaptadores traducen al almacenamiento. */
    public String field() {
        return field;
    }

    /** Dice si el orden es descendente. */
    public boolean desc() {
        return desc;
    }

    /** Compara {@code a} y {@code b} según este criterio (adaptadores en memoria). */
    public int compare(T a, T b) {
        if (comparator == null) {
            return 0;
        }
        int r = comparator.compare(a, b);
        return desc ? -r : r;
    }

    /** Aplica los órdenes en secuencia hasta que uno distingue {@code a} de {@code b}. */
    public static <T> int compareAll(List<Order<T>> orders, T a, T b) {
        for (Order<T> o : orders) {
            int r = o.compare(a, b);
            if (r != 0) {
                return r;
            }
        }
        return 0;
    }

    Order<T> descending() {
        return new Order<>(field, true, comparator);
    }
}
