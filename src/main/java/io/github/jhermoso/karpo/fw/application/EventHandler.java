package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;

/** Reacciona a un evento de dominio. */
@FunctionalInterface
public interface EventHandler {

    void handle(Context ctx, Event evt);
}
