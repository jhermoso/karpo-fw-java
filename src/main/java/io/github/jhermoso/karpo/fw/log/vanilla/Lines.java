package io.github.jhermoso.karpo.fw.log.vanilla;

import io.github.jhermoso.karpo.fw.log.Level;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.locks.ReentrantLock;

/** Lo que comparten los dos manejadores: el nivel mínimo, la escritura de la línea y las fechas. */
abstract class Lines implements Handler {

    private static final DateTimeFormatter SECONDS =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withZone(ZoneOffset.UTC);

    private final Appendable out;
    private final Level min;
    private final ReentrantLock lock = new ReentrantLock();

    Lines(Appendable out, Level min) {
        this.out = java.util.Objects.requireNonNull(out, "out");
        this.min = java.util.Objects.requireNonNull(min, "min");
    }

    @Override
    public final boolean enabled(Level level) {
        return level.compareTo(min) >= 0;
    }

    @Override
    public final void handle(Record record) {
        String line = line(record);
        lock.lock();
        try {
            out.append(line);
        } catch (IOException e) {
            // un registro que no se puede escribir se pierde: registrar no interrumpe a quien llama
        } finally {
            lock.unlock();
        }
    }

    /** La línea entera, con su salto final. */
    abstract String line(Record record);

    /** RFC 3339 en UTC con tres decimales fijos (truncados), como el manejador de texto de slog. */
    static String millis(Instant t) {
        int ms = t.getNano() / 1_000_000;
        return SECONDS.format(t) + "." + (char) ('0' + ms / 100) + (char) ('0' + ms / 10 % 10) + (char) ('0' + ms % 10)
                + "Z";
    }

    /** RFC 3339 en UTC con los decimales justos (ninguno si no hay fracción), como el de JSON. */
    static String nanos(Instant t) {
        StringBuilder b = new StringBuilder(SECONDS.format(t));
        int n = t.getNano();
        if (n != 0) {
            String digits = Integer.toString(1_000_000_000 + n).substring(1);
            int end = digits.length();
            while (digits.charAt(end - 1) == '0') {
                end--;
            }
            b.append('.').append(digits, 0, end);
        }
        return b.append('Z').toString();
    }

    /** Los nanosegundos de una duración; una que no cabe en 64 bits se queda en el extremo. */
    static long nanos(Duration d) {
        try {
            return d.toNanos();
        } catch (ArithmeticException e) {
            return d.isNegative() ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
    }

    /** El mensaje de un fallo; el nombre de su clase si no tiene. */
    static String message(Throwable t) {
        return t.getMessage() != null ? t.getMessage() : t.toString();
    }
}
