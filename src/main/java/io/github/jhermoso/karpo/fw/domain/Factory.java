package io.github.jhermoso.karpo.fw.domain;

/**
 * Encapsula la lógica de creación compleja de un agregado o entidad {@code T} a partir de los
 * parámetros {@code P}, garantizando los invariantes de creación. Los agregados sencillos sólo
 * exponen un constructor o una fábrica estática; {@code Factory} se usa cuando la creación necesita
 * colaboradores (secuencias, políticas, otros repositorios).
 */
@FunctionalInterface
public interface Factory<T, P> {

    /** Crea un {@code T} a partir de {@code params}. */
    T create(Context ctx, P params);
}
