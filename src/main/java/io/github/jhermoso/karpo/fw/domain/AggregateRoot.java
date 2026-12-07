package io.github.jhermoso.karpo.fw.domain;

import java.util.List;

/**
 * La frontera de consistencia de un grupo de entidades y objetos de valor. Sólo las raíces de
 * agregado tienen repositorio.
 *
 * <p>La interfaz está sellada: sólo se implementa heredando de {@link BaseAggregateRoot}, que
 * garantiza que todo agregado lleva una versión (concurrencia optimista) y un buffer de eventos.
 */
public sealed interface AggregateRoot<ID extends Identifier> extends Entity<ID> permits BaseAggregateRoot {

    /** El nombre estable y persistido del tipo de agregado (p. ej. {@code "parties.party"}). */
    String aggregateType();

    /** La versión persistida: 0 significa «nunca persistido». */
    long version();

    /** Los eventos de dominio lanzados desde que se cargó o se guardó por última vez el agregado. */
    List<Event> pendingEvents();

    /** Descarta los eventos pendientes una vez registrados o despachados con seguridad. */
    void clearEvents();

    /**
     * Fija la versión persistida de un agregado. Está reservada a las implementaciones de
     * repositorio (tras insertar o actualizar, o al reconstituir desde el almacenamiento).
     */
    static void markPersisted(AggregateRoot<?> agg, long version) {
        switch (agg) {
            case BaseAggregateRoot<?> base -> base.setVersion(version);
        }
    }
}
