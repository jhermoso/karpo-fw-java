package io.github.jhermoso.karpo.fw.application.messaging;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.MessageSender;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.application.outbox.Relay;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** Funciones de la mensajería de integración. */
public final class Messaging {

    /** Ya reclamado en el inbox: se salta. */
    public static final String OUTCOME_DUPLICATE = "duplicate";
    /** Sin manejador para su tipo: se confirma sin efecto. */
    public static final String OUTCOME_IGNORED = "ignored";

    private static final Pattern TYPE = Pattern.compile("^[a-z][a-z0-9-]*(\\.[a-z][a-z0-9-]*)+\\.v[1-9][0-9]*$");

    private Messaging() {
    }

    /** Dice si un tipo de evento de integración sigue {@code {context}.{fact}.v{n}}. */
    public static boolean validType(String type) {
        return TYPE.matcher(type).matches();
    }

    /** El sobre de cable de un mensaje del outbox de integración. */
    public static Envelope envelope(String source, OutboxMessage m) {
        Objects.requireNonNull(source, "source");
        return new Envelope(java.util.Optional.of(m.id()).filter(s -> !s.isEmpty()), m.eventType(), source,
                m.aggregateId().filter(s -> !s.isEmpty()), m.occurredAt(), m.correlationId(), m.causationId(),
                m.payload());
    }

    /**
     * Un relay que reenvía el outbox de integración de {@code source} a {@code sender}, al menos una
     * vez. Si las opciones no traen nombre, se usa {@code source}.
     */
    public static Relay relay(String source, OutboxStore store, MessageSender sender, Relay.Options options) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(sender, "sender");
        Relay.Options named = options.name().isPresent() ? options : options.withName(source);
        return Relay.forwarder(store, (ctx, m) -> sender.send(ctx, List.of(envelope(source, m))), named);
    }

    /** Cuánto hace que ocurrió el mensaje, según el reloj del dominio. */
    public static Duration lag(Envelope env) {
        return Duration.between(env.occurredAt(), DomainClock.now());
    }
}
