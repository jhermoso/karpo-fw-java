package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.OptionalField;
import io.github.jhermoso.karpo.fw.domain.spec.Spec;
import io.github.jhermoso.karpo.fw.domain.spec.Specification;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Cómo una consulta deja fuera lo que pertenece a parties fusionadas en otra. */
public final class Merged {

    private Merged() {
    }

    /**
     * Los ids de las parties fusionadas, convertidos con {@code id}. Vacía si se pide incluirlas o
     * no hay fuente.
     *
     * @throws io.github.jhermoso.karpo.fw.domain.InvalidIdentityException si la fuente da algo que no es un UUID
     */
    public static <V> List<V> ids(Context ctx, Optional<MergedParties> source, boolean include, Function<UUID, V> id) {
        if (include || source.isEmpty()) {
            return List.of();
        }
        List<V> out = new ArrayList<>();
        for (String s : source.get().mergedParties(ctx)) {
            out.add(id.apply(UUID.parse(s)));
        }
        return List.copyOf(out);
    }

    /** La especificación «el campo no es de una party fusionada»; ninguna si no hay nada que excluir. */
    public static <T, V> List<Specification<T>> without(Context ctx, Optional<MergedParties> source, boolean include,
            Field<T, V> field, Function<UUID, V> id) {
        List<V> ids = ids(ctx, source, include, id);
        return ids.isEmpty() ? List.of() : List.of(field.notIn(ids));
    }

    /** Como {@link #without}, para un campo opcional: pasa también lo que no tiene valor. */
    public static <T, V> List<Specification<T>> withoutOptional(Context ctx, Optional<MergedParties> source,
            boolean include, OptionalField<T, V> field, Function<UUID, V> id) {
        List<V> ids = ids(ctx, source, include, id);
        return ids.isEmpty() ? List.of() : List.of(field.isNull().or(Spec.not(field.in(ids))));
    }
}
