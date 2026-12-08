package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import java.util.List;

/** Apunta los eventos de una operación dentro de su unidad de trabajo (outbox, auditoría...). */
@FunctionalInterface
public interface EventRecorder {

    void record(Context ctx, List<Event> events);
}
