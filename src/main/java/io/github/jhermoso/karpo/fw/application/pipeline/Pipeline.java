package io.github.jhermoso.karpo.fw.application.pipeline;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.IdempotencyKeyed;
import io.github.jhermoso.karpo.fw.application.IdempotencyStore;
import io.github.jhermoso.karpo.fw.application.Middleware;
import io.github.jhermoso.karpo.fw.application.Outcomes;
import io.github.jhermoso.karpo.fw.application.Validatable;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainException;
import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UnitOfWork;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.internal.GoText;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.metrics.Histogram;
import io.github.jhermoso.karpo.fw.metrics.Meter;
import io.github.jhermoso.karpo.fw.metrics.Metrics;
import io.github.jhermoso.karpo.fw.trace.Span;
import io.github.jhermoso.karpo.fw.trace.Tracer;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Los intermediarios estándar de los casos de uso. */
public final class Pipeline {

    /** Atributo de span y campo de registro: el tipo de la petición. */
    public static final String FIELD_REQUEST = "request";
    /** Atributo de span y campo de registro: el desenlace. */
    public static final String FIELD_OUTCOME = "outcome";
    /** El código de regla de una clave de idempotencia repetida con otra petición. */
    public static final String CODE_IDEMPOTENCY_KEY_REUSED = "idempotency.key_reused";

    private Pipeline() {
    }

    /**
     * Rechaza, antes de llegar al manejador, las peticiones {@link Validatable} que no validan. Una
     * {@link DomainException} que no sea de validación se convierte en una {@link ValidationException}
     * con un error sin campo y código {@code invalid}; cualquier otra excepción sigue su curso.
     */
    public static <I, O> Middleware<I, O> validating() {
        return next -> (ctx, in) -> {
            if (in instanceof Validatable v) {
                try {
                    v.validate();
                } catch (ValidationException e) {
                    throw e;
                } catch (DomainException e) {
                    throw new ValidationException(List.of(new FieldError("", "invalid", e.getMessage())));
                }
            }
            return next.handle(ctx, in);
        };
    }

    /** Ejecuta el manejador dentro de {@code uow}. */
    public static <I, O> Middleware<I, O> transactional(UnitOfWork uow) {
        Objects.requireNonNull(uow, "uow");
        return next -> (ctx, in) -> {
            List<O> out = new ArrayList<>(1);
            uow.run(ctx, c -> out.add(next.handle(c, in)));
            return out.getFirst();
        };
    }

    /**
     * Vuelve a ejecutar el manejador cuando falla con {@link ConflictException}, hasta
     * {@code attempts} veces en total, esperando {@code backoff × intento} entre uno y otro. Se pone
     * fuera de {@link #transactional} para que cada intento vaya en una transacción nueva.
     */
    public static <I, O> Middleware<I, O> retryOnConflict(int attempts, Duration backoff) {
        Objects.requireNonNull(backoff, "backoff");
        int total = Math.max(attempts, 1);
        return next -> (ctx, in) -> {
            for (int i = 1;; i++) {
                try {
                    return next.handle(ctx, in);
                } catch (ConflictException e) {
                    if (i >= total) {
                        throw e;
                    }
                }
                try {
                    if (ctx.awaitDone(backoff.multipliedBy(i))) {
                        ctx.throwIfDone();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("interrupted while waiting to retry", e);
                }
            }
        };
    }

    /**
     * Registra cada ejecución con el tipo de petición, la duración, el desenlace y la correlación,
     * que se escribe explícitamente para que la lleve cualquier registrador.
     */
    public static <I, O> Middleware<I, O> logging(Logger logger) {
        Objects.requireNonNull(logger, "logger");
        return next -> (ctx, in) -> {
            long start = System.nanoTime();
            O out;
            try {
                out = next.handle(ctx, in);
            } catch (RuntimeException e) {
                List<Object> args = baseArgs(ctx, in, start);
                args.add("error");
                args.add(String.valueOf(e.getMessage()));
                logger.withContext(ctx).warn("use case failed", args.toArray());
                throw e;
            }
            logger.withContext(ctx).info("use case executed", baseArgs(ctx, in, start).toArray());
            return out;
        };
    }

    private static List<Object> baseArgs(Context ctx, Object in, long start) {
        List<Object> args = new ArrayList<>(List.of(FIELD_REQUEST, in.getClass().getName(), "duration_ms",
                (System.nanoTime() - start) / 1_000_000L));
        Contexts.correlationId(ctx).ifPresent(id -> {
            args.add("correlation_id");
            args.add(id);
        });
        return args;
    }

    /**
     * La telemetría de un caso de uso: un span con el nombre del tipo de la petición, una
     * observación de {@code karpo.usecase.duration} por tipo y desenlace, y una línea de registro
     * sólo cuando falla (Error si es inesperado, Debug si es un rechazo de la taxonomía).
     */
    public static <I, O> Middleware<I, O> observed(Class<I> requestType, Logger logger, Tracer tracer, Meter meter) {
        Objects.requireNonNull(requestType, "requestType");
        Objects.requireNonNull(logger, "logger");
        Objects.requireNonNull(tracer, "tracer");
        Histogram duration = meter.histogram(Metrics.USE_CASE_DURATION, Metrics.UNIT_SECONDS,
                "Duration of use case executions.");
        String request = requestType.getName();
        return next -> (ctx, in) -> {
            long start = System.nanoTime();
            Tracer.Started started = tracer.start(ctx, request);
            Context c = started.context();
            Span span = started.span();
            Throwable failure = null;
            try {
                return next.handle(c, in);
            } catch (RuntimeException | Error e) {
                failure = e; // un Error también es un desenlace «error» (divergencia 50)
                throw e;
            } finally {
                long elapsed = System.nanoTime() - start;
                String outcome = failure == null ? Outcomes.OK : Outcomes.of(failure);
                duration.record(c, elapsed / 1e9, Metrics.LABEL_REQUEST, request, Metrics.LABEL_OUTCOME, outcome);
                span.setAttributes(FIELD_REQUEST, request, FIELD_OUTCOME, outcome);
                if (outcome.equals(Outcomes.ERROR)) {
                    span.recordError(failure);
                }
                span.end();
                if (failure != null) {
                    List<Object> args = new ArrayList<>(List.of(FIELD_REQUEST, request, FIELD_OUTCOME, outcome,
                            "duration_ms", (elapsed / 1000L) / 1000.0, "error", String.valueOf(failure.getMessage())));
                    Contexts.correlationId(c).ifPresent(id -> {
                        args.add("correlation_id");
                        args.add(id);
                    });
                    args.addAll(Traces.logAttrs(c));
                    if (outcome.equals(Outcomes.ERROR)) {
                        logger.withContext(c).error("use case failed", args.toArray());
                    } else {
                        logger.withContext(c).debug("use case rejected", args.toArray());
                    }
                }
            }
        };
    }

    /**
     * Rechaza la petición salvo que el contexto de autorización conceda {@code p}.
     *
     * @throws IllegalArgumentException al componer, si el permiso no está bien formado
     */
    public static <I, O> Middleware<I, O> requirePermission(Permission p) {
        Permission checked = Permission.parse(p.value());
        return next -> (ctx, in) -> {
            Authz.require(ctx, checked);
            return next.handle(ctx, in);
        };
    }

    /**
     * Devuelve el resultado guardado de una petición cuya clave de idempotencia ya se procesó con
     * éxito, en vez de ejecutarla otra vez. La clave pertenece a quien la usó; repetirla con otra
     * petición es una {@link RuleViolationException} con {@link #CODE_IDEMPOTENCY_KEY_REUSED}. El
     * resultado se guarda después de ejecutar, fuera de la transacción.
     *
     * <p><strong>Concurrencia:</strong> no serializa: dos primeras peticiones simultáneas con la
     * misma clave se ejecutan las dos y gana la última escritura.
     *
     * @throws io.github.jhermoso.karpo.fw.json.JsonCodecException al componer, si el resultado no tiene forma JSON
     */
    public static <I, O> Middleware<I, O> idempotent(Class<O> resultType, IdempotencyStore store, Duration ttl) {
        Objects.requireNonNull(store, "store");
        Objects.requireNonNull(ttl, "ttl");
        Json.requireShape(resultType);
        return next -> (ctx, in) -> {
            Optional<String> k = in instanceof IdempotencyKeyed keyed
                    ? keyed.idempotencyKey().filter(s -> !s.isEmpty())
                    : Optional.empty();
            if (k.isEmpty()) {
                return next.handle(ctx, in);
            }
            String key = in.getClass().getName() + ":" + GoText.quote(caller(ctx)) + ":" + k.get();
            String fingerprint = Json.fingerprint(in);
            Optional<RawJson> found = store.get(ctx, key);
            if (found.isPresent()) {
                Stored rec = Json.decode(found.get(), Stored.class);
                if (!rec.request().equals(fingerprint)) {
                    throw new RuleViolationException(CODE_IDEMPOTENCY_KEY_REUSED,
                            "the idempotency key was already used with a different request");
                }
                return Json.decode(rec.result(), resultType);
            }
            O out = next.handle(ctx, in);
            store.put(ctx, key, Json.encode(new Stored(fingerprint, Json.encode(out))), ttl);
            return out;
        };
    }

    /** Quién hace la petición: el sujeto autenticado o, si no, el actor. */
    static String caller(Context ctx) {
        Optional<AuthorizationContext> c = Authz.fromContext(ctx);
        if (c.isPresent() && !c.get().subjectId().isZero()) {
            return c.get().tenantId() + "/" + c.get().subjectId();
        }
        Actor a = Contexts.actorFrom(ctx);
        return a.partyId().isZero() ? a.name() : a.partyId().toString();
    }
}
