package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Un módulo que hace algo al arrancar. */
@FunctionalInterface
public interface Starter {

    void start(Context ctx);
}
