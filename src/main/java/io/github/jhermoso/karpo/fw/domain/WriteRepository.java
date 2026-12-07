package io.github.jhermoso.karpo.fw.domain;

/**
 * El lado de órdenes de un repositorio de agregados.
 *
 * <p>Contrato:
 * <ul>
 *   <li>{@link #save} inserta cuando {@code agg.version() == 0} y actualiza en otro caso, con
 *       concurrencia optimista: la versión almacenada debe ser igual a {@code agg.version()}; si
 *       no, lanza {@link ConflictException}. Insertar una identidad que ya existe también lanza
 *       {@code ConflictException}. Si sale bien, la versión del agregado se incrementa (véase
 *       {@link AggregateRoot#markPersisted});</li>
 *   <li>{@code save} persiste el agregado entero (raíz e hijos) de forma atómica;</li>
 *   <li>{@link #delete} borra el agregado con la misma comprobación de concurrencia optimista;</li>
 *   <li>ambos se unen a la unidad de trabajo presente en {@code ctx}, si la hay.</li>
 * </ul>
 *
 * <p>Los repositorios nunca despachan eventos de dominio: eso es tarea de la capa de aplicación,
 * para que eventos y estado se confirmen juntos.
 */
public interface WriteRepository<ID extends Identifier, T extends AggregateRoot<ID>> {

    /** Inserta o actualiza el agregado. */
    void save(Context ctx, T agg);

    /** Borra el agregado. */
    void delete(Context ctx, T agg);
}
