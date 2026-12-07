package io.github.jhermoso.karpo.fw.domain;

/**
 * Un hecho ocurrido en el dominio. Los eventos concretos son {@code record} inmutables que llevan
 * su {@link EventMeta} como componente y declaran su nombre de tipo estable:
 *
 * <pre>{@code
 * record PartyRegistered(EventMeta meta, String taxId) implements Event {
 *     public String eventType() { return "parties.party_registered"; }
 * }
 * }</pre>
 */
public interface Event {

    /** El nombre estable que se usa para el enrutado, la serialización y las suscripciones. */
    String eventType();

    /** Los metadatos del sobre (id, marca de tiempo, agregado de origen). */
    EventMeta meta();
}
