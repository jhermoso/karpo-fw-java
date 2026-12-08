package io.github.jhermoso.karpo.fw.domain;

/** El contexto se canceló ({@code context.Canceled} de Go). */
public final class CanceledException extends ContextDoneException {

    /** El mensaje del centinela de Go. */
    public static final String MESSAGE = "context canceled";

    /** Crea la excepción con el mensaje del centinela. */
    public CanceledException() {
        super(MESSAGE, null);
    }

    /** Crea la excepción conservando la causa técnica (por ejemplo, una interrupción del hilo). */
    public CanceledException(Throwable cause) {
        super(MESSAGE, cause);
    }
}
