package io.github.jhermoso.karpo.fw.domain.spec;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Function;

/**
 * Fábricas de campos tipados. Los campos se declaran junto al agregado, una vez, y de ellos salen
 * las especificaciones y los criterios de orden. Los nombres de campo son lógicos: cada adaptador
 * los traduce a columnas físicas.
 */
public final class Fields {

    private Fields() {
    }

    /** Declara un campo que admite operadores de igualdad. */
    public static <T, V> Field<T, V> comparable(String name, Function<T, V> get) {
        return new Field<>(name, get);
    }

    /** Declara un campo que admite igualdad, operadores de rango y ordenación por su orden natural. */
    public static <T, V extends Comparable<? super V>> OrderedField<T, V> ordered(String name, Function<T, V> get) {
        return new OrderedField<>(name, get, Comparator.<V>naturalOrder());
    }

    /**
     * Declara un campo ordenado por {@code comparator}. Es el que hay que usar para
     * {@code BigDecimal} (con {@code Comparator.naturalOrder()}): su igualdad es
     * {@code compareTo == 0}.
     */
    public static <T, V> CompareField<T, V> orderedBy(String name, Function<T, V> get, Comparator<? super V> comparator) {
        return new CompareField<>(name, get, comparator);
    }

    /** Declara un campo de cadena. */
    public static <T> TextField<T> text(String name, Function<T, String> get) {
        return new TextField<>(name, get);
    }

    /** Declara un campo de instante. */
    public static <T> TimeField<T> time(String name, Function<T, Instant> get) {
        return new TimeField<>(name, get);
    }

    /** Declara un campo que admite nulo. */
    public static <T, V> OptionalField<T, V> optional(String name, Function<T, Optional<V>> get) {
        return new OptionalField<>(name, get);
    }

    /** Declara una colección hija. El nombre identifica el mapeo de la hija en los adaptadores. */
    public static <T, C> CollectionField<T, C> collection(String name, Function<T, ? extends Collection<C>> get) {
        return new CollectionField<>(name, get);
    }

    /** Declara un campo de instante que admite nulo. */
    public static <T> OptionalTimeField<T> optionalTime(String name, Function<T, Optional<Instant>> get) {
        return new OptionalTimeField<>(name, get);
    }
}
