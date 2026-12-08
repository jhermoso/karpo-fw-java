package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Un módulo que hace algo al parar. */
@FunctionalInterface
public interface Stopper {

    void stop(Context ctx);
}
