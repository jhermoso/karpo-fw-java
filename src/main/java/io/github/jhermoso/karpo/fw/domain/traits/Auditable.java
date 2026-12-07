package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Instant;
import java.util.Optional;

/**
 * Lo implementan los agregados que llevan un {@link Audited}. El sello sólo se escribe mediante
 * {@link #stamp}, que la capa de aplicación llama con el actor de la petición, así que los
 * agregados no pueden falsificarlo.
 */
public interface Auditable {

    /** El componente que guarda el sello. */
    Audited audited();

    /** El sello, si el agregado se ha guardado alguna vez. */
    default Optional<AuditStamp> auditStamp() {
        return audited().auditStamp();
    }

    /**
     * Registra que actor creó (la primera vez) o modificó el agregado en at. Reservada a la capa
     * de aplicación, que la llama antes de guardar.
     */
    static void stamp(Auditable x, Actor actor, Instant at) {
        x.audited().stamp(actor, at);
    }
}
