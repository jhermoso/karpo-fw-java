package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.trace.SpanContext;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Un {@link Logger} sobre un {@link Handler}. Cada línea se enriquece con lo que lleve el contexto
 * dado a {@link #withContext}: los ids de correlación y de causalidad, el span en curso y el id del
 * actor (sólo el id: el nombre es un dato personal). Un atributo dado a mano con la misma clave gana.
 *
 * <p>El orden de los atributos de una línea es: los de {@link #with}, los de la llamada y los del
 * contexto.
 *
 * <p><strong>Concurrencia:</strong> inmutable; {@code with} y {@code withContext} devuelven otro.
 */
public final class VanillaLogger implements Logger {

    public static final String CORRELATION_ID_KEY = "correlation_id";
    public static final String CAUSATION_ID_KEY = "causation_id";
    public static final String ACTOR_KEY = "actor";

    private final Handler handler;
    private final List<Attr> fixed;
    private final Context ctx;

    private VanillaLogger(Handler handler, List<Attr> fixed, Context ctx) {
        this.handler = handler;
        this.fixed = fixed;
        this.ctx = ctx;
    }

    /** Un registrador sobre cualquier manejador. */
    public static VanillaLogger of(Handler handler) {
        return new VanillaLogger(Objects.requireNonNull(handler, "handler"), List.of(), Context.root());
    }

    /** Líneas JSON en {@code out}. */
    public static VanillaLogger json(Appendable out, Level min) {
        return of(new JsonHandler(out, min));
    }

    /** Líneas de texto en {@code out}. */
    public static VanillaLogger text(Appendable out, Level min) {
        return of(new TextHandler(out, min));
    }

    /** Texto en la salida estándar, desde {@code INFO}. */
    public static VanillaLogger standard() {
        return text(System.out, Level.INFO);
    }

    /**
     * El registrador de un proceso desplegado: JSON en la salida estándar, desde {@code INFO}, con
     * los atributos fijos {@code service}, {@code version} y {@code env}; los dos últimos se omiten
     * si faltan o están vacíos.
     */
    public static Logger forService(String service, Optional<String> version, Optional<String> env) {
        List<Object> args = new ArrayList<>(List.of("service", service));
        version.filter(v -> !v.isEmpty()).ifPresent(v -> args.addAll(List.of("version", v)));
        env.filter(e -> !e.isEmpty()).ifPresent(e -> args.addAll(List.of("env", e)));
        return json(System.out, Level.INFO).with(args.toArray());
    }

    @Override
    public void debug(String msg, Object... args) {
        log(Level.DEBUG, msg, args);
    }

    @Override
    public void info(String msg, Object... args) {
        log(Level.INFO, msg, args);
    }

    @Override
    public void warn(String msg, Object... args) {
        log(Level.WARN, msg, args);
    }

    @Override
    public void error(String msg, Object... args) {
        log(Level.ERROR, msg, args);
    }

    @Override
    public Logger with(Object... args) {
        List<Attr> all = new ArrayList<>(fixed);
        all.addAll(Attr.pairs(args));
        return new VanillaLogger(handler, List.copyOf(all), ctx);
    }

    @Override
    public Logger withContext(Context context) {
        return new VanillaLogger(handler, fixed, Objects.requireNonNull(context, "context"));
    }

    private void log(Level level, String msg, Object[] args) {
        if (!handler.enabled(level)) {
            return;
        }
        List<Attr> attrs = new ArrayList<>(fixed);
        attrs.addAll(Attr.pairs(args));
        int given = attrs.size();
        Contexts.correlationId(ctx).ifPresent(id -> add(attrs, given, CORRELATION_ID_KEY, id));
        Contexts.causationId(ctx).ifPresent(id -> add(attrs, given, CAUSATION_ID_KEY, id));
        SpanContext span = Traces.fromContext(ctx).spanContext();
        if (span.isValid()) {
            add(attrs, given, Traces.TRACE_ID_KEY, span.traceId());
            add(attrs, given, Traces.SPAN_ID_KEY, span.spanId());
        }
        Actor actor = Contexts.actorFrom(ctx);
        if (!actor.isSystem()) {
            add(attrs, given, ACTOR_KEY, actor.partyId().toString());
        }
        handler.handle(new Record(Instant.now(), level, msg, attrs));
    }

    /** Añade un atributo del contexto, salvo que su clave ya esté entre los {@code given} primeros. */
    private static void add(List<Attr> attrs, int given, String key, String value) {
        for (int i = 0; i < given; i++) {
            if (attrs.get(i).key().equals(key)) {
                return;
            }
        }
        attrs.add(new Attr(key, value));
    }
}
