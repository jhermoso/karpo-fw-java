package io.github.jhermoso.karpo.fw.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** La implementación de {@link AggregateRoot} de la que hereda todo agregado. */
public abstract non-sealed class BaseAggregateRoot<ID extends Identifier> extends BaseEntity<ID>
    implements AggregateRoot<ID> {

    private final String kind;
    private final List<Event> events = new ArrayList<>();
    private long version;

    /**
     * Valida el tipo y la identidad de un agregado nuevo o reconstituido.
     *
     * @throws InvalidIdentityException si {@code kind} está vacío o si {@code id} es nulo o cero
     */
    protected BaseAggregateRoot(String kind, ID id) {
        if (Objects.requireNonNull(kind, "kind").isEmpty()) {
            throw new InvalidIdentityException("aggregate kind must not be empty");
        }
        super(id);
        this.kind = kind;
    }

    @Override
    public final String aggregateType() {
        return kind;
    }

    @Override
    public final long version() {
        return version;
    }

    /** Dice si el agregado no se ha persistido nunca. */
    public final boolean isNew() {
        return version == 0;
    }

    /**
     * Registra un evento de dominio. Se llama desde los métodos de comportamiento del agregado,
     * después del cambio de estado.
     */
    protected final void raise(Event event) {
        events.add(Objects.requireNonNull(event, "event"));
    }

    /**
     * Devuelve metadatos de evento ya rellenos con la identidad y el tipo de este agregado y la
     * versión que tendrá una vez guardados los cambios pendientes.
     */
    protected final EventMeta newEventMeta() {
        return EventMeta.forAggregate(kind, id().toString(), version + 1);
    }

    /** Una copia inmutable de los eventos lanzados y aún no descartados. */
    @Override
    public final List<Event> pendingEvents() {
        return List.copyOf(events);
    }

    @Override
    public final void clearEvents() {
        events.clear();
    }

    void setVersion(long version) {
        this.version = version;
    }
}
