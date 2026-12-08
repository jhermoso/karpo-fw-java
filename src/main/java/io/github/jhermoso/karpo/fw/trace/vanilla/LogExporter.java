package io.github.jhermoso.karpo.fw.trace.vanilla;

import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.trace.Traces;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Un exportador que escribe cada span como una línea de depuración «span» en un registrador. */
public final class LogExporter implements Exporter {

    private final Logger logger;

    public LogExporter(Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @Override
    public void export(FinishedSpan s) {
        List<Object> args = new ArrayList<>();
        args.addAll(List.of(
                "span", s.name(),
                "kind", s.kind().text(),
                Traces.TRACE_ID_KEY, s.context().traceId(),
                Traces.SPAN_ID_KEY, s.context().spanId(),
                "duration_ms", (s.duration().toNanos() / 1_000) / 1000.0));
        s.parentId().ifPresent(parent -> args.addAll(List.of("parent_span_id", parent)));
        s.error().ifPresent(error -> args.addAll(List.of("error", String.valueOf(error.getMessage()))));
        args.addAll(s.attributes());
        logger.debug("span", args.toArray());
    }
}
