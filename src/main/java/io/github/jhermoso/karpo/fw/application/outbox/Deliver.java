package io.github.jhermoso.karpo.fw.application.outbox;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;

/** Entrega un mensaje del outbox; si lanza, el mensaje queda pendiente para otro intento. */
@FunctionalInterface
public interface Deliver {

    void deliver(Context ctx, OutboxMessage message);
}
