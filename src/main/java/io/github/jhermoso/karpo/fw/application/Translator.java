package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import java.util.List;

/** Traduce un evento de dominio a los eventos de integración que el contexto publica (ninguno, uno o varios). */
@FunctionalInterface
public interface Translator {

    List<IntegrationEvent> translate(Context ctx, Event evt);
}
