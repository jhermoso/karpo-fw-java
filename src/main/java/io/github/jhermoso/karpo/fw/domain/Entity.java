package io.github.jhermoso.karpo.fw.domain;

/** Objeto de dominio definido por su identidad y no por sus atributos. */
public interface Entity<ID extends Identifier> {

    /** La identidad de la entidad. */
    ID id();

    /**
     * Dice si {@code a} y {@code b} son la misma entidad: misma clase concreta y misma identidad.
     * Falso si alguna es {@code null}.
     */
    static boolean sameIdentity(Entity<?> a, Entity<?> b) {
        if (a == null || b == null) {
            return false;
        }
        return a.getClass() == b.getClass() && a.id().equals(b.id());
    }
}
