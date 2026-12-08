package io.github.jhermoso.karpo.fw.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Convierte un valor en otro (por ejemplo, un agregado en su DTO).
 *
 * @param <S> el origen
 * @param <D> el destino
 */
@FunctionalInterface
public interface Mapper<S, D> {

    D map(S source);

    /** Convierte cada elemento, en orden. La lista devuelta no se puede modificar. */
    static <S, D> List<D> mapAll(List<S> source, Mapper<S, D> mapper) {
        List<D> out = new ArrayList<>(source.size());
        for (S s : source) {
            out.add(mapper.map(s));
        }
        return Collections.unmodifiableList(out);
    }
}
