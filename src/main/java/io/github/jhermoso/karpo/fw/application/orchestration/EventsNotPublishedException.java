package io.github.jhermoso.karpo.fw.application.orchestration;

/**
 * El cambio de estado se confirmó, pero algún evento no se pudo publicar en proceso. La causa es el
 * primer fallo; los demás van suprimidos. Cuando la entrega debe estar garantizada se usa el outbox.
 */
public final class EventsNotPublishedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** El texto del centinela de Go. */
    public static final String MESSAGE = "state committed but events not published";

    EventsNotPublishedException(RuntimeException first) {
        super(MESSAGE + ": " + first.getMessage(), first);
    }
}
