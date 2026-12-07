package io.github.jhermoso.karpo.fw.domain;

import io.github.jhermoso.karpo.fw.domain.spec.Order;
import io.github.jhermoso.karpo.fw.domain.spec.Specification;
import java.util.List;

/**
 * El lado de consulta de un repositorio de agregados.
 *
 * <p>Contrato que toda implementación debe cumplir:
 * <ul>
 *   <li>las especificaciones, el orden y la paginación los ejecuta el almacén, nunca cargando la
 *       colección entera y filtrando en memoria; una expresión que el almacén no sabe traducir
 *       falla con {@link UnsupportedException};</li>
 *   <li>«todos los agregados» se pide con {@code Spec.all()} (la especificación nula de Go);</li>
 *   <li>los agregados devueltos llevan su versión persistida;</li>
 *   <li>{@link #get} lanza {@link NotFoundException} cuando el agregado no existe.</li>
 * </ul>
 */
public interface ReadRepository<ID extends Identifier, T extends AggregateRoot<ID>> {

    /**
     * Carga un agregado por su identidad.
     *
     * @throws NotFoundException si no existe
     */
    T get(Context ctx, ID id);

    /** Devuelve los agregados que cumplen {@code spec}, ordenados por {@code order} (y después por identidad). */
    List<T> find(Context ctx, Specification<T> spec, List<Order<T>> order);

    /** Devuelve los agregados que cumplen {@code spec}, ordenados por identidad. */
    default List<T> find(Context ctx, Specification<T> spec) {
        return find(ctx, spec, List.of());
    }

    /** Devuelve una página de los agregados que cumplen {@code spec} más el total. */
    Page<T> findPage(Context ctx, Specification<T> spec, PageRequest<T> page);

    /** Devuelve cuántos agregados cumplen {@code spec}. */
    long count(Context ctx, Specification<T> spec);

    /** Dice si al menos un agregado cumple {@code spec}. */
    boolean exists(Context ctx, Specification<T> spec);
}
