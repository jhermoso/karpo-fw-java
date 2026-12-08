package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UnitOfWork;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Una unidad de trabajo en memoria. Las unidades van en serie (una a la vez); una anidada se une a
 * la exterior; si el trabajo lanza, se deshace lo apuntado con {@link #onRollback}, en orden inverso.
 *
 * <p><strong>Concurrencia:</strong> segura entre hilos.
 */
public final class MemoryStore implements UnitOfWork {

    private final ReentrantLock serial = new ReentrantLock();
    private final Context.Key<Deque<Runnable>> key = Context.Key.of("testing.memoryStore");

    @Override
    public void run(Context ctx, Consumer<Context> work) {
        if (ctx.get(key).isPresent()) {
            work.accept(ctx);
            return;
        }
        serial.lock();
        try {
            Deque<Runnable> undo = new ArrayDeque<>();
            try {
                work.accept(ctx.with(key, undo));
            } catch (RuntimeException | Error e) {
                while (!undo.isEmpty()) {
                    undo.pop().run();
                }
                throw e;
            }
        } finally {
            serial.unlock();
        }
    }

    /** Apunta cómo deshacer un cambio si la unidad en curso falla; fuera de una unidad no hace nada. */
    public void onRollback(Context ctx, Runnable undo) {
        ctx.get(key).ifPresent(pending -> pending.push(undo));
    }

    /** Dice si el contexto está dentro de una unidad de este almacén. */
    public boolean inUnit(Context ctx) {
        return ctx.get(key).isPresent();
    }
}
