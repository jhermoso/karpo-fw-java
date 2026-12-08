package io.github.jhermoso.karpo.fw.log;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * El registrador por defecto del proceso ({@code log.Default} y {@code log.Discard} de Go).
 *
 * <p><strong>Concurrencia:</strong> el destino del proceso vive en un {@link AtomicReference};
 * cambiarlo es visible para los registradores ya entregados por {@link #defaultLogger()}.
 */
public final class Log {

    private static final AtomicReference<Logger> TARGET = new AtomicReference<>(new SystemLogger(List.of()));

    private Log() {
    }

    /**
     * Un registrador que reenvía cada llamada al destino del proceso que haya en ese momento, con
     * sus atributos de {@code with} delante y pasándole el contexto.
     */
    public static Logger defaultLogger() {
        return new Forwarder(List.of(), Context.root());
    }

    /** Un registrador que no escribe nada. */
    public static Logger discard() {
        return Discard.INSTANCE;
    }

    /**
     * Cambia el destino del proceso (lo que en Go es {@code slog.SetDefault}).
     *
     * @return con qué deshacer el cambio: al cerrarlo vuelve el destino que había
     */
    public static Restore setDefault(Logger target) {
        Objects.requireNonNull(target, "target");
        Logger previous = TARGET.getAndSet(target);
        return () -> TARGET.set(previous);
    }

    /** Deshace un {@link #setDefault}. */
    @FunctionalInterface
    public interface Restore extends AutoCloseable {

        @Override
        void close();
    }

    static Object[] join(List<Object> first, Object[] second) {
        List<Object> all = new ArrayList<>(first);
        all.addAll(Arrays.asList(second));
        return all.toArray();
    }

    private record Forwarder(List<Object> args, Context ctx) implements Logger {

        private Logger target() {
            return TARGET.get().withContext(ctx);
        }

        @Override
        public void debug(String msg, Object... more) {
            target().debug(msg, join(args, more));
        }

        @Override
        public void info(String msg, Object... more) {
            target().info(msg, join(args, more));
        }

        @Override
        public void warn(String msg, Object... more) {
            target().warn(msg, join(args, more));
        }

        @Override
        public void error(String msg, Object... more) {
            target().error(msg, join(args, more));
        }

        @Override
        public Logger with(Object... more) {
            return new Forwarder(List.of(join(args, more)), ctx);
        }

        @Override
        public Logger withContext(Context context) {
            return new Forwarder(args, Objects.requireNonNull(context, "context"));
        }
    }

    private enum Discard implements Logger {
        INSTANCE;

        @Override
        public void debug(String msg, Object... args) {
            // nada
        }

        @Override
        public void info(String msg, Object... args) {
            // nada
        }

        @Override
        public void warn(String msg, Object... args) {
            // nada
        }

        @Override
        public void error(String msg, Object... args) {
            // nada
        }

        @Override
        public Logger with(Object... args) {
            return this;
        }

        @Override
        public Logger withContext(Context ctx) {
            return this;
        }
    }
}
