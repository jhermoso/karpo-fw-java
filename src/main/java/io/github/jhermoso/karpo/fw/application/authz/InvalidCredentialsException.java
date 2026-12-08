package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;

/** La credencial no vale. */
public final class InvalidCredentialsException extends UnauthorizedException {

    private static final long serialVersionUID = 1L;

    public InvalidCredentialsException() {
        super("invalid credentials");
    }
}
