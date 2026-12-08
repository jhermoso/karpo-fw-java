package io.github.jhermoso.karpo.fw.events;

import io.github.jhermoso.karpo.fw.application.Dispatcher;
import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import java.util.Objects;
import java.util.function.BiConsumer;

/** Suscripción tipada a un despachador. */
public final class Events {

    /** El tipo comodín: quien se suscribe a él recibe todos los eventos. */
    public static final String WILDCARD = Dispatcher.WILDCARD_EVENT_TYPE;

    private Events() {
    }

    /**
     * Suscribe {@code handler} a los eventos de nombre {@code type}, que llegan ya como {@code E}.
     *
     * @throws IllegalStateException al despachar, si con ese nombre llega un evento de otra clase
     */
    public static <E extends Event> Subscription subscribe(Dispatcher dispatcher, String type, Class<E> eventClass,
            BiConsumer<Context, E> handler) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(eventClass, "eventClass");
        Objects.requireNonNull(handler, "handler");
        return dispatcher.subscribe(type, (ctx, evt) -> {
            if (!eventClass.isInstance(evt)) {
                throw new IllegalStateException(
                        "events: handler for " + type + " received " + evt.getClass().getName());
            }
            handler.accept(ctx, eventClass.cast(evt));
        });
    }
}
