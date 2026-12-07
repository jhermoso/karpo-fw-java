package io.github.jhermoso.karpo.fw.domain;

import java.util.List;
import java.util.function.Function;

/** Una página de resultados más el número total de coincidencias. */
public record Page<T>(List<T> items, long total, long number, int size, long totalPages) {

    public Page {
        items = List.copyOf(items);
    }

    /** Construye una página y calcula {@code totalPages}. Un tamaño no positivo pasa a ser el de por defecto. */
    public static <T> Page<T> of(List<T> items, long total, long number, int size) {
        int pageSize = size <= 0 ? PageRequest.DEFAULT_PAGE_SIZE : size;
        return new Page<>(items, total, number, pageSize, (total + pageSize - 1) / pageSize);
    }

    /** Convierte los elementos de la página (p. ej. agregados en DTO) y conserva los metadatos de paginación. */
    public <U> Page<U> map(Function<? super T, ? extends U> fn) {
        List<U> mapped = items.stream().<U>map(fn).toList();
        return new Page<>(mapped, total, number, size, totalPages);
    }
}
