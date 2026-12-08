package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.log.Level;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Un registro ya compuesto: lo que recibe un {@link Handler}. Inmutable. */
public record Record(Instant time, Level level, String message, List<Attr> attrs) {

    public Record {
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(message, "message");
        attrs = List.copyOf(attrs);
    }
}
