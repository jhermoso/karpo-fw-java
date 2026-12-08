package io.github.jhermoso.karpo.fw.events;

import io.github.jhermoso.karpo.fw.application.EventDecoder;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.UnsupportedException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Qué clase decodifica cada nombre de evento. Lo usa quien lee eventos guardados como JSON (el
 * outbox). El nombre es explícito: cada registro dice nombre y clase.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; se puede registrar mientras se decodifica.
 */
public final class Registry implements EventDecoder {

    private final ConcurrentHashMap<String, Class<? extends Event>> classes = new ConcurrentHashMap<>();

    /**
     * Registra la clase que decodifica el nombre {@code type}; un registro posterior del mismo
     * nombre sustituye al anterior.
     *
     * @throws io.github.jhermoso.karpo.fw.json.JsonCodecException si la clase no tiene forma JSON
     */
    public <E extends Event> void register(String type, Class<E> eventClass) {
        Objects.requireNonNull(type, "type");
        Json.requireShape(eventClass);
        classes.put(type, eventClass);
    }

    /**
     * @throws UnsupportedException si el nombre no está registrado
     * @throws IllegalStateException si el evento decodificado declara otro nombre (un registro mal emparejado)
     */
    @Override
    public Event decode(String eventType, RawJson payload) {
        Class<? extends Event> eventClass = classes.get(eventType);
        if (eventClass == null) {
            throw new UnsupportedException("event type " + GoText.quote(eventType) + " is not registered");
        }
        Event evt = Json.decode(payload, eventClass);
        if (!evt.eventType().equals(eventType)) {
            throw new IllegalStateException("events: " + eventClass.getName() + " is registered as "
                    + GoText.quote(eventType) + " but declares " + GoText.quote(evt.eventType()));
        }
        return evt;
    }

    /** El JSON de un evento. */
    public static RawJson encode(Event evt) {
        return Json.encode(evt);
    }
}
