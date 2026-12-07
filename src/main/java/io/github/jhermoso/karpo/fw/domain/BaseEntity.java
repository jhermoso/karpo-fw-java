package io.github.jhermoso.karpo.fw.domain;

/** Clase base de las entidades. Guarda una identidad validada y no nula. */
public abstract class BaseEntity<ID extends Identifier> implements Entity<ID> {

    private final ID id;

    /**
     * Valida {@code id}.
     *
     * @throws InvalidIdentityException si {@code id} es {@code null} o es el valor cero
     */
    protected BaseEntity(ID id) {
        if (id == null) {
            throw new InvalidIdentityException("identifier must not be zero");
        }
        if (id.isZero()) {
            throw new InvalidIdentityException(id.getClass().getName() + " must not be zero");
        }
        this.id = id;
    }

    @Override
    public final ID id() {
        return id;
    }
}
