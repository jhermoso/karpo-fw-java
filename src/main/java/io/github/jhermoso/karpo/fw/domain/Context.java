package io.github.jhermoso.karpo.fw.domain;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * El contexto de una operación: lo que en Go es {@code context.Context}. Es un objeto inmutable que
 * se pasa explícitamente, como <strong>primer parámetro</strong>, a toda operación que en Go lo
 * recibe. Nunca es estado ambiental.
 *
 * <p>Lleva valores (el actor de la petición, la transacción en curso...) y, opcionalmente, un
 * <em>ámbito de cancelación</em> con o sin plazo ({@link #withCancel()}, {@link
 * #withTimeout(Duration)}). Cancelar <strong>no interrumpe hilos</strong>: quien quiere enterarse
 * pregunta con {@link #isDone()}, {@link #throwIfDone()} o espera con {@link #awaitDone(Duration)}.
 *
 * <p><strong>Concurrencia:</strong> los valores son inmutables y el ámbito de cancelación es seguro
 * entre hilos: se puede cancelar desde un hilo y observarlo desde otro. La causa de la terminación
 * (cancelado o plazo vencido) se fija una sola vez y no cambia.
 */
public final class Context {

    private static final Context ROOT = new Context(null, null, null, null);

    private final Context parent;
    private final Key<?> key;
    /** {@code null} sólo en los nodos de {@link #without(Key)}: la clave queda tapada. */
    private final Object value;
    /** El ámbito de cancelación más cercano de la cadena, o {@code null} si no hay ninguno. */
    private final Scope scope;

    private Context(Context parent, Key<?> key, Object value, Scope scope) {
        this.parent = parent;
        this.key = key;
        this.value = value;
        this.scope = scope;
    }

    /** El contexto vacío del que derivan los demás ({@code context.Background()} de Go). */
    public static Context root() {
        return ROOT;
    }

    /** Devuelve un contexto hijo que además lleva {@code value} bajo {@code key}. Éste no cambia. */
    public <T> Context with(Key<T> key, T value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        return new Context(this, key, value, scope);
    }

    /**
     * Devuelve un contexto hijo en el que {@code key} no tiene valor, aunque un antepasado lo tenga.
     * Éste no cambia.
     */
    public Context without(Key<?> key) {
        Objects.requireNonNull(key, "key");
        return new Context(this, key, null, scope);
    }

    /** El valor guardado bajo {@code key} en este contexto o en el antepasado más cercano que lo tenga. */
    public <T> Optional<T> get(Key<T> key) {
        Objects.requireNonNull(key, "key");
        for (Context c = this; c != ROOT; c = c.parent) {
            if (c.key == key) {
                @SuppressWarnings("unchecked") // with() sólo guarda un T bajo una Key<T>
                T found = (T) c.value;
                return Optional.ofNullable(found);
            }
        }
        return Optional.empty();
    }

    /**
     * Un contexto hijo que se puede cancelar ({@code context.WithCancel}). Cancelar el padre lo
     * cancela también; cancelarlo no afecta al padre. Hay que cerrar el resultado (con {@code try})
     * para que el padre deje de retenerlo.
     */
    public Cancelable withCancel() {
        return derive(false, 0L);
    }

    /**
     * Un contexto hijo que termina solo cuando pasa {@code timeout} ({@code context.WithTimeout}).
     * El plazo efectivo es el menor entre éste y el del padre. Con {@code timeout <= 0} nace
     * vencido. Hay que cerrar el resultado (con {@code try}).
     */
    public Cancelable withTimeout(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        return derive(true, System.nanoTime() + clampNanos(timeout));
    }

    private Cancelable derive(boolean hasDeadline, long deadline) {
        Scope child = new Scope(scope, hasDeadline, deadline);
        Context context = new Context(this, null, null, child);
        return new Handle(context, child);
    }

    /** ¿Ha terminado este contexto (cancelado o con el plazo vencido)? */
    public boolean isDone() {
        return scope != null && scope.cause() != Cause.NONE;
    }

    /**
     * Lanza si el contexto ha terminado.
     *
     * @throws CanceledException si se canceló
     * @throws DeadlineExceededException si venció el plazo
     */
    public void throwIfDone() {
        if (scope == null) {
            return;
        }
        switch (scope.cause()) {
            case CANCELED -> throw new CanceledException();
            case DEADLINE -> throw new DeadlineExceededException();
            case NONE -> {
                // sigue vivo
            }
        }
    }

    /** El tiempo que queda hasta el plazo: vacío si no hay plazo, {@link Duration#ZERO} si venció. */
    public Optional<Duration> remaining() {
        if (scope == null || !scope.hasDeadline) {
            return Optional.empty();
        }
        return Optional.of(Duration.ofNanos(Math.max(0L, scope.deadline - System.nanoTime())));
    }

    /**
     * Espera a que el contexto termine, como mucho {@code max} (y como mucho hasta el plazo).
     *
     * @return {@code true} si el contexto ha terminado; {@code false} si pasó {@code max} sin que
     *     terminara. En un contexto sin ámbito de cancelación equivale a dormir {@code max}.
     * @throws InterruptedException si interrumpen al hilo mientras espera
     */
    public boolean awaitDone(Duration max) throws InterruptedException {
        Objects.requireNonNull(max, "max");
        long nanos = clampNanos(max);
        if (scope == null) {
            Thread.sleep(Duration.ofNanos(nanos));
            return false;
        }
        return scope.await(nanos);
    }

    /** Cuántos ámbitos hijos retiene el de este contexto; sólo para las pruebas del paquete. */
    int retainedChildren() {
        if (scope == null) {
            return 0;
        }
        synchronized (scope) {
            return scope.children == null ? 0 : scope.children.size();
        }
    }

    /** Nanosegundos de una duración, entre 0 y un tope que no desborda al sumarlo a nanoTime. */
    private static long clampNanos(Duration d) {
        if (d.isNegative() || d.isZero()) {
            return 0L;
        }
        if (d.compareTo(Scope.MAX) >= 0) {
            return Scope.MAX.toNanos();
        }
        return d.toNanos();
    }

    /**
     * Un contexto cancelable y el mando para cancelarlo: lo que en Go son el contexto y la función
     * {@code cancel} que devuelven {@code WithCancel} y {@code WithTimeout}.
     */
    public interface Cancelable extends AutoCloseable {

        /** El contexto que termina al cancelar. */
        Context context();

        /** Termina el contexto y sus descendientes. Idempotente. */
        void cancel();

        /** {@link #cancel()} y además deja de estar retenido por el padre. Idempotente. */
        @Override
        void close();
    }

    private record Handle(Context context, Scope scope) implements Cancelable {

        @Override
        public void cancel() {
            scope.cancel(Cause.CANCELED);
        }

        @Override
        public void close() {
            scope.cancel(Cause.CANCELED);
            scope.detach();
        }
    }

    private enum Cause {
        NONE,
        CANCELED,
        DEADLINE
    }

    /**
     * Si el instante {@code deadline} ya llegó en {@code now} (los dos de nanoTime). En la
     * igualdad ya ha vencido, como {@code context.WithDeadline} de Go, y así {@code await}
     * nunca llega a {@code wait(0, 0)}, que en Java espera para siempre.
     */
    static boolean expired(long deadline, long now) {
        return deadline - now <= 0;
    }

    /** Ámbito de cancelación. Todo su estado mutable se toca con el monitor del ámbito cogido. */
    private static final class Scope {

        /** Unos 146 años: cabe de sobra en la aritmética de nanoTime. */
        static final Duration MAX = Duration.ofNanos(Long.MAX_VALUE / 2);

        final Scope parent;
        final boolean hasDeadline;
        final long deadline;
        private Cause cause = Cause.NONE;
        private Set<Scope> children;

        Scope(Scope parent, boolean hasDeadline, long deadline) {
            this.parent = parent;
            if (parent != null && parent.hasDeadline && (!hasDeadline || parent.deadline - deadline < 0)) {
                this.hasDeadline = true;
                this.deadline = parent.deadline;
            } else {
                this.hasDeadline = hasDeadline;
                this.deadline = deadline;
            }
            if (parent != null) {
                Cause inherited = parent.adopt(this);
                if (inherited != Cause.NONE) {
                    this.cause = inherited;
                }
            }
        }

        /** Apunta al hijo; si este ámbito ya terminó, devuelve su causa en vez de apuntarlo. */
        private Cause adopt(Scope child) {
            cause(); // fija «plazo» si acaba de vencer
            synchronized (this) {
                if (cause != Cause.NONE) {
                    return cause;
                }
                if (children == null) {
                    children = new HashSet<>();
                }
                children.add(child);
                return Cause.NONE;
            }
        }

        /** La causa, fijando «plazo» si acaba de vencer. */
        Cause cause() {
            synchronized (this) {
                if (cause != Cause.NONE) {
                    return cause;
                }
            }
            if (hasDeadline && expired(deadline, System.nanoTime())) {
                cancel(Cause.DEADLINE);
                synchronized (this) {
                    return cause;
                }
            }
            return Cause.NONE;
        }

        void cancel(Cause why) {
            Cause fixed = why;
            if (why == Cause.CANCELED && hasDeadline && expired(deadline, System.nanoTime())) {
                fixed = Cause.DEADLINE; // el plazo venció antes de que nadie mirase
            }
            List<Scope> toCancel;
            synchronized (this) {
                if (cause != Cause.NONE) {
                    return;
                }
                cause = fixed;
                toCancel = children == null ? List.of() : List.copyOf(children);
                children = null;
                notifyAll();
            }
            for (Scope child : toCancel) { // fuera del monitor: cada hijo coge el suyo
                child.cancel(fixed);
            }
        }

        void detach() {
            if (parent != null) {
                synchronized (parent) {
                    if (parent.children != null) {
                        parent.children.remove(this);
                    }
                }
            }
        }

        boolean await(long maxNanos) throws InterruptedException {
            long end = System.nanoTime() + maxNanos;
            while (true) {
                if (cause() != Cause.NONE) {
                    return true;
                }
                long now = System.nanoTime();
                long left = hasDeadline ? Math.min(end - now, deadline - now) : end - now;
                if (expired(left, 0)) {
                    return cause() != Cause.NONE;
                }
                synchronized (this) {
                    if (cause == Cause.NONE) {
                        long millis = left / 1_000_000L;
                        wait(millis, (int) (left % 1_000_000L));
                    }
                }
            }
        }
    }

    /**
     * Clave de un valor del contexto. La igualdad es <strong>por identidad</strong>: dos claves con
     * el mismo nombre son distintas, como las claves privadas de Go, así que un paquete que guarda
     * su clave en un campo privado es el único que puede leer su valor.
     */
    public static final class Key<T> {

        private final String name;

        private Key(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        /** Crea una clave nueva. El nombre sólo sirve para las trazas. */
        public static <T> Key<T> of(String name) {
            return new Key<>(name);
        }

        /** El nombre de la clave. */
        public String name() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
