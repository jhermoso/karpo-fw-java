package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;

/**
 * Un caso de uso: recibe una petición y devuelve un resultado (el {@code Handler[In, Out]} de Go;
 * sirve igual para comandos y consultas). Los fallos se lanzan.
 *
 * @param <I> la petición
 * @param <O> el resultado
 */
@FunctionalInterface
public interface Handler<I, O> {

    O handle(Context ctx, I in);

    /**
     * Envuelve {@code h} con los intermediarios: el primero queda el más exterior, así que es el
     * primero que ve la petición y el último que ve el resultado.
     */
    @SafeVarargs
    static <I, O> Handler<I, O> chain(Handler<I, O> h, Middleware<I, O>... middlewares) {
        Handler<I, O> out = h;
        for (int i = middlewares.length - 1; i >= 0; i--) {
            out = middlewares[i].apply(out);
        }
        return out;
    }
}
