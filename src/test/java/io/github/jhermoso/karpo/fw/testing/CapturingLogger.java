package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Logger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Un registrador que guarda lo que recibe. Los que salen de {@code with} y {@code withContext}
 * escriben en la misma lista. Seguro entre hilos.
 */
public final class CapturingLogger implements Logger {

    /**
     * Un registro.
     *
     * @param level el nivel
     * @param message el mensaje
     * @param args los atributos de {@code with} seguidos de los de la llamada
     * @param context el contexto de {@code withContext}, o la raíz
     */
    public record Entry(Level level, String message, List<Object> args, Context context) {

        /** El último valor bajo {@code key}. */
        public Optional<Object> attr(String key) {
            Object found = null;
            for (int i = 0; i + 1 < args.size(); i += 2) {
                if (key.equals(args.get(i))) {
                    found = args.get(i + 1);
                }
            }
            return Optional.ofNullable(found);
        }
    }

    private final List<Entry> entries;
    private final List<Object> args;
    private final Context context;

    public CapturingLogger() {
        this(new CopyOnWriteArrayList<>(), List.of(), Context.root());
    }

    private CapturingLogger(List<Entry> entries, List<Object> args, Context context) {
        this.entries = entries;
        this.args = args;
        this.context = context;
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public List<Entry> at(Level level) {
        return entries.stream().filter(e -> e.level() == level).toList();
    }

    public List<String> messages() {
        return entries.stream().map(Entry::message).toList();
    }

    private void log(Level level, String msg, Object[] more) {
        List<Object> all = new ArrayList<>(args);
        all.addAll(Arrays.asList(more));
        entries.add(new Entry(level, msg, java.util.Collections.unmodifiableList(all), context));
    }

    @Override
    public void debug(String msg, Object... more) {
        log(Level.DEBUG, msg, more);
    }

    @Override
    public void info(String msg, Object... more) {
        log(Level.INFO, msg, more);
    }

    @Override
    public void warn(String msg, Object... more) {
        log(Level.WARN, msg, more);
    }

    @Override
    public void error(String msg, Object... more) {
        log(Level.ERROR, msg, more);
    }

    @Override
    public Logger with(Object... more) {
        List<Object> all = new ArrayList<>(args);
        all.addAll(Arrays.asList(more));
        return new CapturingLogger(entries, all, context);
    }

    @Override
    public Logger withContext(Context ctx) {
        return new CapturingLogger(entries, args, ctx);
    }
}
