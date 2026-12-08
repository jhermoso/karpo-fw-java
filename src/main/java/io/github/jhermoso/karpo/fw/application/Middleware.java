package io.github.jhermoso.karpo.fw.application;

/**
 * Un intermediario: envuelve un caso de uso con otro.
 *
 * @param <I> la petición
 * @param <O> el resultado
 */
@FunctionalInterface
public interface Middleware<I, O> {

    Handler<I, O> apply(Handler<I, O> next);
}
