package io.github.jhermoso.karpo.fw.trace;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** El span en el contexto y las claves con que una traza aparece en cabeceras y registros. */
public final class Traces {

    /** La cabecera W3C con que la traza cruza procesos. */
    public static final String TRACE_PARENT_HEADER = "traceparent";

    /** Las claves de los atributos de registro. */
    public static final String TRACE_ID_KEY = "trace_id";
    public static final String SPAN_ID_KEY = "span_id";

    private static final Context.Key<Span> SPAN = Context.Key.of("trace.span");

    static final Span NOOP_SPAN = new Span() {
        @Override
        public SpanContext spanContext() {
            return SpanContext.NONE;
        }

        @Override
        public void setName(String name) {
            // nada
        }

        @Override
        public void setAttributes(Object... kv) {
            // nada
        }

        @Override
        public void recordError(Throwable error) {
            // nada
        }

        @Override
        public void end() {
            // nada
        }
    };

    static final Tracer NOOP_TRACER = (ctx, name, config) -> new Tracer.Started(ctx, NOOP_SPAN);

    private Traces() {
    }

    public static Context contextWithSpan(Context ctx, Span span) {
        return ctx.with(SPAN, span);
    }

    /** El span del contexto; si no lleva ninguno, el span vacío (nunca {@code null}). */
    public static Span fromContext(Context ctx) {
        return ctx.get(SPAN).orElse(NOOP_SPAN);
    }

    /** Los atributos de registro de la traza del contexto; vacía si no hay un span válido. */
    public static List<Object> logAttrs(Context ctx) {
        SpanContext sc = fromContext(ctx).spanContext();
        if (!sc.isValid()) {
            return List.of();
        }
        return List.of(TRACE_ID_KEY, sc.traceId(), SPAN_ID_KEY, sc.spanId());
    }
}
