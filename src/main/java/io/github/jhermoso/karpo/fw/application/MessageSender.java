package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** Envía sobres a los demás contextos. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface MessageSender {

    void send(Context ctx, List<Envelope> envelopes);
}
