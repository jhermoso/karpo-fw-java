package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.RawJson;

/** Reconstruye un evento de dominio a partir de su tipo y su carga. */
@FunctionalInterface
public interface EventDecoder {

    Event decode(String eventType, RawJson payload);
}
