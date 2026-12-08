package io.github.jhermoso.karpo.fw.log;

import io.github.jhermoso.karpo.fw.domain.Context;

/**
 * El registrador que usa el framework. {@code args} son pares clave-valor, como en {@code slog}.
 *
 * <p><strong>Concurrencia:</strong> una implementación debe admitir llamadas desde varios hilos;
 * {@link #with} y {@link #withContext} devuelven otro registrador y no cambian éste.
 */
public interface Logger {

    void debug(String msg, Object... args);

    void info(String msg, Object... args);

    void warn(String msg, Object... args);

    void error(String msg, Object... args);

    /** Un registrador que añade {@code args} delante de los de cada llamada. */
    Logger with(Object... args);

    /** Un registrador que toma del contexto lo que sepa leer de él (correlación, traza, actor). */
    Logger withContext(Context ctx);
}
