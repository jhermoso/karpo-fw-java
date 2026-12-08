package io.github.jhermoso.karpo.fw.log;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/**
 * El destino inicial del proceso: el {@code System.Logger} «karpo» del JDK. Escribe el mensaje
 * seguido de {@code clave=valor} por cada par. No lee nada del contexto.
 */
record SystemLogger(List<Object> args) implements Logger {

    private static final System.Logger JDK = System.getLogger("karpo");

    /** El texto de un registro: el mensaje y sus pares; un último argumento sin pareja sale con {@code !BADKEY}. */
    static String line(String msg, Object[] all) {
        StringBuilder b = new StringBuilder(msg);
        for (int i = 0; i < all.length; i += 2) {
            if (i + 1 < all.length) {
                b.append(' ').append(all[i]).append('=').append(all[i + 1]);
            } else {
                b.append(" !BADKEY=").append(all[i]);
            }
        }
        return b.toString();
    }

    private void log(System.Logger.Level level, String msg, Object[] more) {
        if (JDK.isLoggable(level)) {
            JDK.log(level, line(msg, Log.join(args, more)));
        }
    }

    @Override
    public void debug(String msg, Object... more) {
        log(System.Logger.Level.DEBUG, msg, more);
    }

    @Override
    public void info(String msg, Object... more) {
        log(System.Logger.Level.INFO, msg, more);
    }

    @Override
    public void warn(String msg, Object... more) {
        log(System.Logger.Level.WARNING, msg, more);
    }

    @Override
    public void error(String msg, Object... more) {
        log(System.Logger.Level.ERROR, msg, more);
    }

    @Override
    public Logger with(Object... more) {
        return new SystemLogger(List.of(Log.join(args, more)));
    }

    @Override
    public Logger withContext(Context ctx) {
        return this;
    }
}
