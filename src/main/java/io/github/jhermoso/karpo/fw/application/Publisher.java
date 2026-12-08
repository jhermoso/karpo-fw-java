package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;

/** Publica eventos de dominio. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface Publisher {

    void publish(Context ctx, Event evt);
}
