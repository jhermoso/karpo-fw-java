package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.domain.spec.Order;
import java.util.List;

/**
 * Selecciona una página (empezando en 1) y su orden. {@code sort} va tipado por el agregado.
 *
 * <p>Una petición está siempre normalizada: el constructor pone la página 1 si el número es menor,
 * el tamaño por defecto si no es positivo, y lo limita a {@link #MAX_PAGE_SIZE}.
 */
public record PageRequest<T>(long number, int size, List<Order<T>> sort) {

    /** El tamaño de página cuando no se pide ninguno. */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** El tamaño de página máximo. */
    public static final int MAX_PAGE_SIZE = 1000;

    public PageRequest {
        number = Math.max(number, 1);
        size = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        sort = List.copyOf(sort);
    }

    /** Una petición sin orden. */
    public static <T> PageRequest<T> of(long number, int size) {
        return new PageRequest<>(number, size, List.of());
    }

    /** Una petición con orden. */
    public static <T> PageRequest<T> of(long number, int size, List<Order<T>> sort) {
        return new PageRequest<>(number, size, sort);
    }

    /**
     * El número de elementos que hay que saltar. Un número de página tan grande que el producto
     * desbordaría da {@link Long#MAX_VALUE}: una página más allá del final de cualquier resultado,
     * nunca un desplazamiento negativo.
     */
    public long offset() {
        if (number - 1 > Long.MAX_VALUE / size) {
            return Long.MAX_VALUE;
        }
        return (number - 1) * size;
    }
}
