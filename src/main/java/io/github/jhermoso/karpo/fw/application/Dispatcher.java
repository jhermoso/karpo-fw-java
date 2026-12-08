package io.github.jhermoso.karpo.fw.application;

/** Un publicador al que además se pueden suscribir manejadores. */
public interface Dispatcher extends Publisher {

    /** El tipo con que un manejador se suscribe a todos los eventos. */
    String WILDCARD_EVENT_TYPE = "*";

    Subscription subscribe(String eventType, EventHandler handler);
}
