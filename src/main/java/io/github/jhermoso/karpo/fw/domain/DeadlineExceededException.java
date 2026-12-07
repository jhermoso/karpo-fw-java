package io.github.jhermoso.karpo.fw.domain;

/** Venció el plazo del contexto ({@code context.DeadlineExceeded} de Go). */
public final class DeadlineExceededException extends ContextDoneException {

    /** El mensaje del centinela de Go. */
    public static final String MESSAGE = "context deadline exceeded";

    /** Crea la excepción con el mensaje del centinela. */
    public DeadlineExceededException() {
        super(MESSAGE, null);
    }
}
