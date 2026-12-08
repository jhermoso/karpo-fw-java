package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** Donde esperan los eventos hasta que se entregan. Debe admitir llamadas desde varios hilos. */
public interface OutboxStore {

    void append(Context ctx, List<OutboxMessage> messages);

    /** Los pendientes más antiguos, como mucho {@code limit}, con menos de {@code maxAttempts} fallos. */
    List<OutboxMessage> pending(Context ctx, int limit, int maxAttempts);

    void markProcessed(Context ctx, String id);

    void markFailed(Context ctx, String id, Throwable cause);
}
