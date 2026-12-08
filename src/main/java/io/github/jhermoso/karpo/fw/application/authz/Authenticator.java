package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.Context;

/** Convierte una credencial en un {@link Principal}. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface Authenticator {

    /**
     * @throws NoCredentialsException si no hay credencial
     * @throws InvalidCredentialsException si la credencial no es de las suyas o no vale
     */
    Principal authenticate(Context ctx, String credentials);
}
