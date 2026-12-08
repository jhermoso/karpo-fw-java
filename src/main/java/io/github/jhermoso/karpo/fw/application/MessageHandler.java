package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Recibe un sobre de otro contexto. */
@FunctionalInterface
public interface MessageHandler {

    void handleMessage(Context ctx, Envelope env);
}
