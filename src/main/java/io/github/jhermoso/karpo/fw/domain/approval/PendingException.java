package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.ConflictException;

/**
 * El conflicto de pedir una acción cuando ya hay una solicitud pendiente del mismo grupo sobre el
 * mismo objetivo ({@code approval.ErrPending} de Go).
 */
public final class PendingException extends ConflictException {

    /** Crea la excepción con el mensaje del centinela. */
    public PendingException() {
        super("approval.pending: there is already a pending request for this target");
    }
}
