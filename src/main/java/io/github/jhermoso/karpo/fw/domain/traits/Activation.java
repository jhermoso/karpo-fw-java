package io.github.jhermoso.karpo.fw.domain.traits;

/**
 * El estado activo/inactivo de un agregado. Nace activo.
 *
 * <p>{@link #activate()} y {@link #deactivate()} dicen si el estado ha cambiado, para que el
 * agregado lance su propio evento sólo en las transiciones reales.
 */
public final class Activation {

    private boolean active;

    /** Un estado activo. */
    public Activation() {
        this.active = true;
    }

    private Activation(boolean active) {
        this.active = active;
    }

    /** Reconstruye el estado desde la persistencia. */
    public static Activation restored(boolean active) {
        return new Activation(active);
    }

    /** Dice si el agregado está activo. */
    public boolean isActive() {
        return active;
    }

    /** Activa el estado y dice si ha cambiado. */
    public boolean activate() {
        boolean changed = !active;
        active = true;
        return changed;
    }

    /** Desactiva el estado y dice si ha cambiado. */
    public boolean deactivate() {
        boolean changed = active;
        active = false;
        return changed;
    }
}
