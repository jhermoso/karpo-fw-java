package io.github.jhermoso.karpo.fw.application.authorization;

import io.github.jhermoso.karpo.fw.application.authz.Authenticator;
import io.github.jhermoso.karpo.fw.application.authz.InvalidCredentialsException;
import io.github.jhermoso.karpo.fw.application.authz.NoCredentialsException;
import java.util.List;

/** Varios autenticadores en fila: cada uno reconoce su clase de credencial. */
public final class Authenticators {

    private Authenticators() {
    }

    /**
     * Un autenticador que prueba cada uno en orden y devuelve el primer principal.
     *
     * <ul>
     *   <li>Si uno dice que no hay credencial, se acaba ahí con ese fallo.
     *   <li>Si uno dice que la credencial no vale, se prueba el siguiente.
     *   <li>Cualquier otro fallo se recuerda (el primero) y se sigue; si nadie autentica, se lanza ése.
     *   <li>Si nadie autentica y no hubo otro fallo: credencial no válida; sin autenticadores, sin credencial.
     * </ul>
     */
    public static Authenticator of(Authenticator... all) {
        List<Authenticator> chain = List.of(all);
        return (ctx, credentials) -> {
            RuntimeException failure = null;
            for (Authenticator a : chain) {
                try {
                    return a.authenticate(ctx, credentials);
                } catch (NoCredentialsException e) {
                    throw e;
                } catch (InvalidCredentialsException e) {
                    // no es de las suyas: prueba el siguiente
                } catch (RuntimeException e) {
                    if (failure == null) {
                        failure = e;
                    }
                }
            }
            if (failure != null) {
                throw failure;
            }
            if (chain.isEmpty()) {
                throw new NoCredentialsException();
            }
            throw new InvalidCredentialsException();
        };
    }
}
