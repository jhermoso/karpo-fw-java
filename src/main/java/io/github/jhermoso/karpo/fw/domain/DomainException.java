package io.github.jhermoso.karpo.fw.domain;

/**
 * Raíz de los errores de dominio. Clasifica los fallos con independencia de la capa que los produce:
 * la capa de distribución los traduce a códigos de estado HTTP (404, 409, 400, 422...).
 *
 * <p>Las ocho categorías corresponden a los ocho errores centinela de Go. El conjunto es cerrado:
 * un {@code switch} de patrones sobre {@code DomainException} con las ocho es exhaustivo. Dentro de
 * una categoría cualquiera puede añadir subclases (los «subcentinelas» de Go), y quien atrapa la
 * categoría las atrapa también.
 *
 * <p>Cada categoría se construye sin argumentos (el centinela desnudo), con un detalle (el
 * {@code fmt.Errorf("%w: ...")} de Go) o, las que los tienen, con sus datos. Las excepciones de
 * dominio no se envuelven unas en otras.
 */
public abstract sealed class DomainException extends RuntimeException
    permits NotFoundException, ConflictException, ValidationException, RuleViolationException,
            UnauthorizedException, ForbiddenException, InvalidIdentityException, UnsupportedException {

    DomainException(String message) {
        super(message);
    }
}
