package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;

/** El registro de mensajes ya recibidos por cada consumidor: claim reclama el mensaje y dice si es la primera vez que ese consumidor lo ve. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface InboxStore {

    boolean claim(Context ctx, String consumer, String messageId);
}
