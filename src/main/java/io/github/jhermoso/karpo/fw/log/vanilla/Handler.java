package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.log.Level;

/**
 * El destino de los registros de un {@link VanillaLogger}.
 *
 * <p><strong>Concurrencia:</strong> {@link #handle} se llama desde varios hilos a la vez; cada
 * implementación serializa lo que escribe.
 */
public interface Handler {

    /** Dice si un registro de ese nivel se escribiría: si no, ni se compone. */
    boolean enabled(Level level);

    /** Escribe el registro. No lanza: un fallo al escribir se descarta. */
    void handle(Record record);
}
