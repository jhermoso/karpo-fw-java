package io.github.jhermoso.karpo.fw.application.outbox;

import io.github.jhermoso.karpo.fw.application.EventRecorder;
import java.util.List;

/** Combina registradores de eventos. */
public final class Recorders {

    private Recorders() {
    }

    /**
     * Un registrador que llama a los dados en orden, en la misma unidad de trabajo; el primer fallo
     * corta y se relanza tal cual.
     */
    public static EventRecorder of(EventRecorder... recorders) {
        List<EventRecorder> all = List.of(recorders);
        return (ctx, events) -> {
            for (EventRecorder r : all) {
                r.record(ctx, events);
            }
        };
    }
}
