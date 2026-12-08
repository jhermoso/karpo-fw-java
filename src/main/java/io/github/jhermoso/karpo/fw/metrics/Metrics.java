package io.github.jhermoso.karpo.fw.metrics;

/** Los nombres, unidades y etiquetas de las métricas que emite el framework. */
public final class Metrics {

    /** Unidades. */
    public static final String UNIT_SECONDS = "s";
    public static final String UNIT_NONE = "";

    /** Histograma (s): method, route, status. */
    public static final String HTTP_SERVER_REQUEST_DURATION = "http.server.request.duration";
    /** Histograma (s): request, outcome. */
    public static final String USE_CASE_DURATION = "karpo.usecase.duration";
    /** Histograma (s): engine, operation, outcome. */
    public static final String DB_OPERATION_DURATION = "db.client.operation.duration";
    /** Indicador: engine, state. */
    public static final String DB_CONNECTIONS = "db.client.connections";
    /** Contador: event_type, outcome. */
    public static final String OUTBOX_RELAYED = "karpo.outbox.relayed";
    /** Indicador (s): outbox. */
    public static final String OUTBOX_OLDEST_PENDING_AGE = "karpo.outbox.oldest_pending_age";
    /** Contador: consumer, event_type, outcome. */
    public static final String MESSAGING_HANDLED = "karpo.messaging.handled";
    /** Histograma (s): consumer, event_type. */
    public static final String MESSAGING_LAG = "karpo.messaging.lag";

    /** Claves de etiqueta. */
    public static final String LABEL_METHOD = "method";
    public static final String LABEL_ROUTE = "route";
    public static final String LABEL_STATUS = "status";
    public static final String LABEL_REQUEST = "request";
    public static final String LABEL_OUTCOME = "outcome";
    public static final String LABEL_ENGINE = "engine";
    public static final String LABEL_OPERATION = "operation";
    public static final String LABEL_STATE = "state";
    public static final String LABEL_EVENT_TYPE = "event_type";
    public static final String LABEL_CONSUMER = "consumer";
    public static final String LABEL_OUTBOX = "outbox";

    private Metrics() {
    }
}
