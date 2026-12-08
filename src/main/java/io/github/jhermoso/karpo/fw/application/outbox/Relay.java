package io.github.jhermoso.karpo.fw.application.outbox;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.EventDecoder;
import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.application.OutboxStore;
import io.github.jhermoso.karpo.fw.application.Outcomes;
import io.github.jhermoso.karpo.fw.application.Publisher;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.metrics.Counter;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.StartConfig;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lleva los mensajes del outbox a su destino (un {@link Publisher} o una {@link Deliver} a medida).
 * La entrega es al menos una vez: los destinatarios deben ser idempotentes con el id del evento.
 *
 * <p><strong>Concurrencia:</strong> sin estado mutable propio; se puede llamar desde varios hilos.
 * Dos relays sobre el mismo almacén pueden entregar un mensaje dos veces. El grupo de indicadores de
 * antigüedad compartido por nombre va bajo cerrojo.
 */
public final class Relay {

    /**
     * Las opciones de un relay.
     *
     * @param batchSize cuántos mensajes se leen por vuelta
     * @param maxAttempts tras cuántos fallos se aparca un mensaje
     * @param logger dónde se escriben los fallos de entrega
     * @param name el nombre del outbox en métricas y registros; vacío es {@code outbox}
     * @param tracer el trazador de las entregas
     * @param meter el medidor del contador y del indicador de antigüedad
     */
    public record Options(int batchSize, int maxAttempts, Logger logger, Optional<String> name, Tracer tracer,
            Meter meter) {

        public static final Options DEFAULTS = new Options(100, 10, Log.defaultLogger(), Optional.empty(),
                Tracer.noop(), Meter.noop());

        public Options {
            Objects.requireNonNull(logger, "logger");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(tracer, "tracer");
            Objects.requireNonNull(meter, "meter");
        }

        public Options withBatchSize(int n) {
            return new Options(n, maxAttempts, logger, name, tracer, meter);
        }

        public Options withMaxAttempts(int n) {
            return new Options(batchSize, n, logger, name, tracer, meter);
        }

        public Options withLogger(Logger l) {
            return new Options(batchSize, maxAttempts, l, name, tracer, meter);
        }

        public Options withName(String n) {
            return new Options(batchSize, maxAttempts, logger, Optional.of(n).filter(s -> !s.isEmpty()), tracer,
                    meter);
        }

        public Options withTelemetry(Tracer t, Meter m) {
            return new Options(batchSize, maxAttempts, logger, name, t, m);
        }
    }

    private static final String DEFAULT_NAME = "outbox";
    private static final String PENDING_AGE_HELP = "Age of the oldest outbox message still pending delivery.";
    private static final Duration PENDING_AGE_TIMEOUT = Duration.ofSeconds(2);

    /** Los grupos de relays que comparten indicador, por medidor (por identidad) y nombre. */
    private static final Map<Meter, Map<String, List<Relay>>> PENDING_AGES = new IdentityHashMap<>();

    private final OutboxStore store;
    private final Deliver deliver;
    private final int batchSize;
    private final int maxAttempts;
    private final Logger logger;
    private final String name;
    private final Tracer tracer;
    private final Counter relayed;

    private Relay(OutboxStore store, Deliver deliver, Options options) {
        this.store = Objects.requireNonNull(store, "store");
        this.deliver = Objects.requireNonNull(deliver, "deliver");
        Objects.requireNonNull(options, "options");
        this.batchSize = options.batchSize();
        this.maxAttempts = options.maxAttempts();
        this.logger = options.logger();
        this.name = options.name().orElse(DEFAULT_NAME);
        this.tracer = options.tracer();
        this.relayed = options.meter().counter(Metrics.OUTBOX_RELAYED, Metrics.UNIT_NONE,
                "Outbox messages handed to the publisher, by outcome.");
    }

    /** Un relay que decodifica los eventos y se los pasa a {@code publisher}. */
    public static Relay of(OutboxStore store, EventDecoder decoder, Publisher publisher, Options options) {
        Objects.requireNonNull(decoder, "decoder");
        Objects.requireNonNull(publisher, "publisher");
        return forwarder(store, (ctx, m) -> {
            Event evt = decoder.decode(m.eventType(), m.payload());
            Context c = Contexts.withCausationId(Contexts.withCorrelationId(ctx, m.correlationId()), m.id());
            publisher.publish(c, evt);
        }, options);
    }

    /** Un relay con una entrega a medida (por ejemplo, la de integración, que no decodifica). */
    public static Relay forwarder(OutboxStore store, Deliver deliver, Options options) {
        Relay r = new Relay(store, deliver, options);
        if (options.meter() != Meter.noop()) {
            registerPendingAge(options.meter(), r);
        }
        return r;
    }

    private static void registerPendingAge(Meter meter, Relay r) {
        List<Relay> group;
        boolean created;
        synchronized (PENDING_AGES) {
            Map<String, List<Relay>> byName = PENDING_AGES.computeIfAbsent(meter, k -> new HashMap<>());
            group = byName.get(r.name);
            created = group == null;
            if (created) {
                group = new CopyOnWriteArrayList<>();
                byName.put(r.name, group);
            }
            group.add(r);
        }
        if (created) {
            List<Relay> relays = group;
            meter.gauge(Metrics.OUTBOX_OLDEST_PENDING_AGE, Metrics.UNIT_SECONDS, PENDING_AGE_HELP,
                    () -> oldest(relays), Metrics.LABEL_OUTBOX, r.name);
        }
    }

    /** La mayor antigüedad del grupo; -1 sólo si no se ha podido leer ninguno. */
    private static double oldest(List<Relay> relays) {
        double age = -1;
        for (Relay r : relays) {
            age = Math.max(age, r.oldestPendingAge());
        }
        return age;
    }

    /** Pregunta al almacén por el pendiente más antiguo: 0 si no hay, -1 si no se puede leer. */
    double oldestPendingAge() {
        try (Context.Cancelable c = Context.root().withTimeout(PENDING_AGE_TIMEOUT)) {
            List<OutboxMessage> msgs = store.pending(c.context(), 1, maxAttempts);
            if (msgs.isEmpty()) {
                return 0;
            }
            Duration age = Duration.between(msgs.getFirst().occurredAt(), DomainClock.now());
            return Math.max(age.toNanos() / 1e9, 0);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void deliver(Context ctx, OutboxMessage m) {
        Tracer.Started started = tracer.start(ctx, "outbox relay " + m.eventType(),
                StartConfig.DEFAULTS.withKind(Kind.PRODUCER).withNewRoot());
        Span span = started.span();
        span.setAttributes("outbox", name, "event_type", m.eventType(), "message_id", m.id());
        m.correlationId().ifPresent(id -> span.setAttributes("correlation_id", id));
        m.causationId().ifPresent(id -> span.setAttributes("causation_id", id));
        String outcome = Outcomes.OK;
        try {
            deliver.deliver(started.context(), m);
        } catch (RuntimeException | Error e) { // un Error también es «error» (divergencia 50)
            outcome = Outcomes.ERROR;
            span.recordError(e);
            throw e;
        } finally {
            span.end();
            relayed.add(started.context(), 1, Metrics.LABEL_EVENT_TYPE, m.eventType(), Metrics.LABEL_OUTCOME,
                    outcome);
        }
    }

    /**
     * Entrega un lote de pendientes. Un fallo de entrega se registra y se marca en el almacén; no es
     * un fallo de la vuelta.
     *
     * @return cuántos se entregaron y marcaron
     * @throws RuntimeException el primer fallo del almacén, con los demás suprimidos (el recuento se pierde)
     */
    public int relayOnce(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        List<OutboxMessage> msgs = store.pending(ctx, batchSize, maxAttempts);
        int delivered = 0;
        List<RuntimeException> errors = new ArrayList<>();
        for (OutboxMessage m : msgs) {
            try {
                deliver(ctx, m);
            } catch (RuntimeException e) {
                logger.warn("outbox delivery failed", "outbox", name, "message_id", m.id(), "event_type",
                        m.eventType(), "attempt", m.attempts() + 1, "correlation_id", m.correlationId().orElse(""),
                        "causation_id", m.causationId().orElse(""), "error", String.valueOf(e.getMessage()));
                try {
                    store.markFailed(ctx, m.id(), e);
                } catch (RuntimeException markError) {
                    errors.add(markError);
                }
                continue;
            }
            try {
                store.markProcessed(ctx, m.id());
            } catch (RuntimeException markError) {
                errors.add(markError);
                continue;
            }
            delivered++;
        }
        if (!errors.isEmpty()) {
            RuntimeException first = errors.getFirst();
            errors.stream().skip(1).filter(e -> e != first).forEach(first::addSuppressed);
            throw first;
        }
        return delivered;
    }

    /**
     * Retransmite hasta que el contexto termina o interrumpen al hilo: tras cada tanda espera
     * {@code interval}. Vuelve con normalidad en los dos casos.
     */
    public void run(Context ctx, Duration interval) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(interval, "interval");
        while (!ctx.isDone()) {
            while (true) {
                int n;
                try {
                    n = relayOnce(ctx);
                } catch (RuntimeException e) {
                    if (!ctx.isDone()) {
                        logger.error("outbox relay iteration failed", "outbox", name, "error",
                                String.valueOf(e.getMessage()));
                    }
                    break;
                }
                if (n < batchSize) {
                    break;
                }
            }
            try {
                if (ctx.awaitDone(interval)) {
                    return;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
