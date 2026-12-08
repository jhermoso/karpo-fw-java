package io.github.jhermoso.karpo.fw.messaging.inprocess;

/** Un consumidor falló al recibir un mensaje. La causa es el fallo del consumidor. */
public final class DeliveryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    DeliveryException(String consumer, String messageId, String type, RuntimeException cause) {
        super("consumer " + consumer + ", message " + messageId + " (" + type + "): " + cause.getMessage(), cause);
    }
}
