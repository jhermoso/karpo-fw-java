package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * El sello de auditoría de un agregado. El historial de cambios no se guarda dentro del agregado:
 * la capa de aplicación lo registra en un log de auditoría junto con el cambio de estado.
 *
 * <p>El sello sólo se escribe mediante {@link Auditable#stamp}: el método que lo cambia tiene
 * acceso de paquete, así que un agregado no puede falsificarlo.
 */
public final class Audited {

    private Optional<AuditStamp> stamp;

    /** Un agregado sin sellar: aún no se ha guardado. */
    public Audited() {
        this.stamp = Optional.empty();
    }

    private Audited(AuditStamp stamp) {
        this.stamp = Optional.of(stamp);
    }

    /** Reconstruye el sello desde la persistencia. */
    public static Audited restored(AuditStamp stamp) {
        return new Audited(Objects.requireNonNull(stamp, "stamp"));
    }

    /** El sello, si el agregado se ha guardado alguna vez. */
    public Optional<AuditStamp> auditStamp() {
        return stamp;
    }

    /** El instante de creación (vacío hasta que se guarda por primera vez). */
    public Optional<Instant> createdAt() {
        return stamp.map(AuditStamp::createdAt);
    }

    /** Quién lo creó. */
    public Optional<Actor> createdBy() {
        return stamp.map(AuditStamp::createdBy);
    }

    /** El instante de la última modificación (vacío si nunca se ha modificado). */
    public Optional<Instant> modifiedAt() {
        return stamp.flatMap(AuditStamp::modifiedAt);
    }

    /** Quién lo modificó por última vez. */
    public Optional<Actor> modifiedBy() {
        return stamp.flatMap(AuditStamp::modifiedBy);
    }

    /** El primer sello es la creación; los siguientes, la modificación. */
    void stamp(Actor actor, Instant at) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(at, "at");
        stamp = Optional.of(stamp
                .map(s -> new AuditStamp(s.createdAt(), s.createdBy(), Optional.of(at), Optional.of(actor)))
                .orElseGet(() -> new AuditStamp(at, actor, Optional.empty(), Optional.empty())));
    }
}
