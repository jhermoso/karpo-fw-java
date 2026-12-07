package io.github.jhermoso.karpo.fw.domain;

/** El contrato completo de repositorio de una raíz de agregado. */
public interface Repository<ID extends Identifier, T extends AggregateRoot<ID>>
    extends ReadRepository<ID, T>, WriteRepository<ID, T> {
}
