package io.github.jhermoso.karpo.fw.domain.traits;

/** Lo implementan los agregados que se pueden activar y desactivar. */
public interface Activatable {

    /** Dice si el agregado está activo. */
    boolean isActive();
}
