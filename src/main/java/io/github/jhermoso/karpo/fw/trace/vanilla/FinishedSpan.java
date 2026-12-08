package io.github.jhermoso.karpo.fw.trace.vanilla;

import io.github.jhermoso.karpo.fw.trace.Kind;
import io.github.jhermoso.karpo.fw.trace.SpanContext;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Un span terminado, tal como llega a un {@link Exporter}.
 *
 * @param name el nombre
 * @param kind el papel
 * @param context su identidad
 * @param parentId el id del span padre; vacío en la raíz de una traza
 * @param start cuándo empezó
 * @param end cuándo terminó
 * @param attributes pares clave-valor, en el orden en que se pusieron
 * @param error lo que puso {@code recordError}
 */
public record FinishedSpan(String name, Kind kind, SpanContext context, Optional<String> parentId, Instant start,
        Instant end, List<Object> attributes, Optional<Throwable> error) {

    public FinishedSpan {
        attributes = Collections.unmodifiableList(new java.util.ArrayList<>(attributes));
    }

    public Duration duration() {
        return Duration.between(start, end);
    }

    public boolean hasParent() {
        return parentId.isPresent();
    }

    /** El último valor puesto bajo {@code key}. */
    public Optional<Object> attr(String key) {
        Object found = null;
        for (int i = 0; i + 1 < attributes.size(); i += 2) {
            if (key.equals(attributes.get(i))) {
                found = attributes.get(i + 1);
            }
        }
        return Optional.ofNullable(found);
    }
}
