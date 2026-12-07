package io.github.jhermoso.karpo.fw.domain.spec;

/**
 * El contrato que aceptan los repositorios. {@link Spec} es la implementación estándar; otros tipos
 * pueden implementarlo siempre que su {@link #expr()} sea traducible.
 *
 * <p>Una especificación tiene dos caras que se construyen juntas y nunca pueden divergir: la
 * evaluación en memoria contra un candidato y un árbol de expresiones que los adaptadores de
 * persistencia traducen a su lenguaje de consulta.
 */
public interface Specification<T> {

    /** Evalúa la regla en memoria. */
    boolean isSatisfiedBy(T candidate);

    /** Devuelve el árbol de expresiones traducible de la regla. */
    Expr expr();
}
