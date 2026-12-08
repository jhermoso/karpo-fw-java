package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Resuelve lo que un principal puede hacer. Nunca lanza: lo que no sabe lo dice en la resolución. */
@FunctionalInterface
public interface Resolver {

    Resolution resolve(Context ctx, Principal principal, Request request);
}
