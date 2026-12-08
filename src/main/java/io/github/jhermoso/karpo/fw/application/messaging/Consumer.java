package io.github.jhermoso.karpo.fw.application.messaging;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.InboxStore;
import io.github.jhermoso.karpo.fw.application.MessageHandler;
import io.github.jhermoso.karpo.fw.application.Outcomes;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UnitOfWork;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.metrics.Counter;
import io.github.jhermoso.karpo.fw.metrics.Histogram;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.StartConfig;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * El {@link MessageHandler} de un contexto aguas abajo. Cada mensaje se maneja en una unidad de
 * trabajo junto con su reclamación del inbox: los duplicados se saltan y un manejador que falla
 * deshace la reclamación, así que la reentrega se procesa de nuevo.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; se puede registrar un manejador mientras
 * se consumen mensajes. Los manejadores se llaman sin cerrojo.
 */
public final class Consumer implements MessageHandler {

    /** Un manejador tipado de un evento de integración. */
    @FunctionalInterface
    public interface Handler<E> {

        void handle(Context ctx, E evt, Envelope env);
    }

    private interface Raw {

        void handle(Context ctx, Envelope env);
    }

    private record Telemetry(Logger logger, Tracer tracer, Counter handled, Histogram lag) {
    }

    private final String name;
    private final InboxStore inbox;
    private final UnitOfWork uow;
    private final ConcurrentHashMap<String, Raw> handlers = new ConcurrentHashMap<>();
    private volatile Telemetry tel;

    public Consumer(String name, InboxStore inbox, UnitOfWork uow) {
        this.name = Objects.requireNonNull(name, "name");
        this.inbox = Objects.requireNonNull(inbox, "inbox");
        this.uow = Objects.requireNonNull(uow, "uow");
    }

    /** El nombre del consumidor: la partición del inbox. */
    public String name() {
        return name;
    }

    /**
     * Registra el manejador del evento de integración {@code type}. Los campos desconocidos del
     * documento se ignoran.
     */
    public <E> Consumer handle(String type, Class<E> eventClass, Handler<E> fn) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(eventClass, "eventClass");
        Objects.requireNonNull(fn, "fn");
        handlers.put(type, (ctx, env) -> fn.handle(ctx, Json.decode(env.data(), eventClass), env));
        return this;
    }

    /** Los tipos que maneja (para suscribir un transporte); una copia. */
    public List<String> types() {
        return List.copyOf(new ArrayList<>(handlers.keySet()));
    }

    /**
     * Instrumenta el consumidor: un span por mensaje, el contador {@code karpo.messaging.handled},
     * el histograma {@code karpo.messaging.lag} y una línea de registro cuando un manejador falla.
     */
    public Consumer withTelemetry(Logger logger, Tracer tracer, Meter meter) {
        Objects.requireNonNull(logger, "logger");
        Objects.requireNonNull(tracer, "tracer");
        Objects.requireNonNull(meter, "meter");
        tel = new Telemetry(logger, tracer,
                meter.counter(Metrics.MESSAGING_HANDLED, Metrics.UNIT_NONE,
                        "Integration messages handled by a consumer, by outcome."),
                meter.histogram(Metrics.MESSAGING_LAG, Metrics.UNIT_SECONDS,
                        "Time between an integration event and its handling.",
                        0.01, 0.05, 0.1, 0.5, 1, 5, 15, 60, 300, 1800, 3600));
        return this;
    }

    /**
     * Maneja un sobre. Un tipo sin manejador se confirma sin efecto.
     *
     * @throws ValidationException si el sobre no tiene id
     * @throws io.github.jhermoso.karpo.fw.json.JsonCodecException si los datos no se decodifican
     */
    @Override
    public void handleMessage(Context ctx, Envelope env) {
        Objects.requireNonNull(ctx, "ctx");
        Raw h = handlers.get(env.type());
        Telemetry t = tel;
        if (h == null) {
            if (t != null) {
                t.handled().add(ctx, 1, Metrics.LABEL_CONSUMER, name, Metrics.LABEL_EVENT_TYPE, "other",
                        Metrics.LABEL_OUTCOME, Messaging.OUTCOME_IGNORED);
            }
            return;
        }
        Context c = Contexts.withCorrelationId(ctx, env.correlationId());
        if (env.id().isPresent()) {
            c = Contexts.withCausationId(c, env.id().get());
        }
        Span span = null;
        if (t != null) {
            Tracer.Started started = t.tracer().start(c, "consume " + env.type(),
                    StartConfig.DEFAULTS.withKind(Kind.CONSUMER).withNewRoot());
            c = started.context();
            span = started.span();
            span.setAttributes("consumer", name, "event_type", env.type(), "message_id", env.id().orElse(""));
            Span s = span;
            env.correlationId().ifPresent(id -> s.setAttributes("correlation_id", id));
            env.causationId().ifPresent(id -> s.setAttributes("causation_id", id));
        }
        boolean[] duplicate = {false};
        try {
            if (env.id().isEmpty()) {
                throw new ValidationException("envelope without id");
            }
            String id = env.id().get();
            uow.run(c, u -> {
                if (!inbox.claim(u, name, id)) {
                    duplicate[0] = true;
                    return;
                }
                h.handle(u, env);
            });
        } catch (RuntimeException | Error e) {
            done(t, span, c, env, false, e);
            throw e;
        }
        done(t, span, c, env, duplicate[0], null);
    }

    private void done(Telemetry t, Span span, Context ctx, Envelope env, boolean duplicate, Throwable err) {
        if (t == null) {
            return;
        }
        String outcome = Outcomes.OK;
        if (err != null) {
            outcome = Outcomes.ERROR;
            span.recordError(err);
        } else if (duplicate) {
            outcome = Messaging.OUTCOME_DUPLICATE;
        }
        span.setAttributes("outcome", outcome);
        span.end();
        t.handled().add(ctx, 1, Metrics.LABEL_CONSUMER, name, Metrics.LABEL_EVENT_TYPE, env.type(),
                Metrics.LABEL_OUTCOME, outcome);
        if (outcome.equals(Outcomes.OK)) {
            t.lag().record(ctx, Math.max(Messaging.lag(env).toNanos() / 1e9, 0), Metrics.LABEL_CONSUMER, name,
                    Metrics.LABEL_EVENT_TYPE, env.type());
        }
        if (err != null) {
            List<Object> args = new ArrayList<>(List.of("consumer", name, "event_type", env.type(), "message_id",
                    env.id().orElse(""), "correlation_id", env.correlationId().orElse(""), "error",
                    String.valueOf(err.getMessage())));
            args.addAll(Traces.logAttrs(ctx));
            t.logger().withContext(ctx).warn("integration message failed", args.toArray());
        }
    }
}
