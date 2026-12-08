package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;

/** La petición no trae credencial. */
public final class NoCredentialsException extends UnauthorizedException {

    private static final long serialVersionUID = 1L;

    public NoCredentialsException() {
        super("no credentials");
    }
}
