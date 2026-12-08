package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;

/** El identificador de {@link Widget}. */
public final class WidgetId extends UuidIdentifier {

    public WidgetId(UUID value) {
        super(value);
    }

    public static WidgetId generate() {
        return new WidgetId(UUID.generate());
    }
}
