package io.github.jhermoso.karpo.fw.testing;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/** Lanza el mismo cuerpo en varios hilos a la vez, para las pruebas de concurrencia. */
public final class Threads {

    private static final long LIMIT_SECONDS = 30;

    private Threads() {
    }

    /**
     * Ejecuta {@code body} en {@code n} hilos que salen juntos de una barrera, cada uno con su
     * índice (de 0 a n-1), y espera a que terminen. Si alguno falla, relanza el primer fallo con
     * los demás como suprimidos.
     */
    public static void race(int n, IntConsumer body) {
        CyclicBarrier start = new CyclicBarrier(n);
        CountDownLatch done = new CountDownLatch(n);
        List<Throwable> failures = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            int index = k;
            Thread thread = new Thread(() -> {
                try {
                    start.await(LIMIT_SECONDS, TimeUnit.SECONDS);
                    body.accept(index);
                } catch (Throwable t) {
                    synchronized (failures) {
                        failures.add(t);
                    }
                } finally {
                    done.countDown();
                }
            }, "race-" + k);
            thread.setDaemon(true);
            threads.add(thread);
            thread.start();
        }
        boolean finished;
        try {
            finished = done.await(LIMIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for the threads", e);
        }
        if (!finished) {
            threads.forEach(Thread::interrupt);
            throw new AssertionError("the threads did not finish in " + LIMIT_SECONDS + " s");
        }
        synchronized (failures) {
            if (!failures.isEmpty()) {
                AssertionError error = new AssertionError("a thread failed: " + failures.get(0), failures.get(0));
                failures.stream().skip(1).forEach(error::addSuppressed);
                throw error;
            }
        }
    }
}
