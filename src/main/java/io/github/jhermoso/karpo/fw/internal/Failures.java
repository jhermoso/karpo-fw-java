package io.github.jhermoso.karpo.fw.internal;

import java.util.List;

/** Cómo se lanzan varios fallos a la vez: el primero, con los demás como suprimidos. */
public final class Failures {

    private Failures() {
    }

    /** No hace nada con una lista vacía; si no, lanza el primero con los demás suprimidos. */
    public static void throwFirst(List<? extends RuntimeException> failures) {
        if (failures.isEmpty()) {
            return;
        }
        RuntimeException first = failures.get(0);
        for (RuntimeException other : failures) {
            if (other != first) { // el mismo fallo dos veces no se puede suprimir a sí mismo
                first.addSuppressed(other);
            }
        }
        throw first;
    }
}
