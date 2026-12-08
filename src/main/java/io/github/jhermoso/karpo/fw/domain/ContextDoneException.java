package io.github.jhermoso.karpo.fw.domain;

/**
 * El contexto de la operación terminó antes que ella: lo que en Go es {@code ctx.Err()} distinto de
 * nil. No es una {@link DomainException}: no pertenece a la taxonomía de errores del dominio.
 */
public abstract sealed class ContextDoneException extends RuntimeException
        permits CanceledException, DeadlineExceededException {

    ContextDoneException(String message, Throwable cause) {
        super(message, cause);
    }
}
