package io.github.jhermoso.karpo.fw.application.hosting;

import io.github.jhermoso.karpo.fw.application.Module;
import io.github.jhermoso.karpo.fw.application.Starter;
import io.github.jhermoso.karpo.fw.application.Stopper;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Valida las dependencias de los módulos y ejecuta su ciclo de vida en orden de dependencias.
 *
 * <p><strong>Concurrencia:</strong> confinado al hilo que arranca y para la aplicación.
 */
public final class Host {

    private enum State { VISITING, DONE }

    private final List<Module> ordered;
    private int started;

    private Host(List<Module> ordered) {
        this.ordered = ordered;
    }

    /**
     * Ordena los módulos para que cada uno vaya después de sus dependencias; entre independientes,
     * por nombre.
     *
     * @throws IllegalArgumentException ante un nombre duplicado, una dependencia desconocida o un ciclo
     */
    public static Host of(List<? extends Module> modules) {
        Map<String, Module> byName = new LinkedHashMap<>();
        for (Module m : modules) {
            if (byName.putIfAbsent(m.name(), m) != null) {
                throw new IllegalArgumentException("module " + GoText.quote(m.name()) + " registered twice");
            }
        }
        for (Module m : modules) {
            for (String dep : m.dependencies()) {
                if (!byName.containsKey(dep)) {
                    throw new IllegalArgumentException("module " + GoText.quote(m.name())
                            + " depends on unknown module " + GoText.quote(dep));
                }
            }
        }
        List<String> names = new ArrayList<>(byName.keySet());
        names.sort(GoText::compareCodePoints);
        Map<String, State> state = new HashMap<>();
        List<Module> ordered = new ArrayList<>();
        for (String n : names) {
            visit(n, new ArrayList<>(), byName, state, ordered);
        }
        return new Host(ordered);
    }

    private static void visit(String name, List<String> path, Map<String, Module> byName, Map<String, State> state,
            List<Module> ordered) {
        State s = state.get(name);
        if (s == State.DONE) {
            return;
        }
        if (s == State.VISITING) {
            List<String> cycle = new ArrayList<>(path);
            cycle.add(name);
            throw new IllegalArgumentException("module dependency cycle: [" + String.join(" ", cycle) + "]");
        }
        state.put(name, State.VISITING);
        List<String> deps = new ArrayList<>(byName.get(name).dependencies());
        deps.sort(GoText::compareCodePoints);
        path.add(name);
        for (String dep : deps) {
            visit(dep, path, byName, state, ordered);
        }
        path.removeLast();
        state.put(name, State.DONE);
        ordered.add(byName.get(name));
    }

    /** Los módulos en orden de dependencias; una copia. */
    public List<Module> modules() {
        return List.copyOf(ordered);
    }

    /**
     * Arranca los módulos en orden. Si uno falla, para los ya arrancados.
     *
     * @throws ModuleException con el fallo de arranque; los fallos de parada, suprimidos
     */
    public void start(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        for (int i = 0; i < ordered.size(); i++) {
            Module m = ordered.get(i);
            if (m instanceof Starter s) {
                try {
                    s.start(ctx);
                } catch (RuntimeException e) {
                    started = i;
                    ModuleException failure = new ModuleException("starting", m.name(), e);
                    try {
                        stop(ctx);
                    } catch (ModuleException stopFailure) {
                        failure.addSuppressed(stopFailure);
                        for (Throwable t : stopFailure.getSuppressed()) {
                            failure.addSuppressed(t);
                        }
                    }
                    throw failure;
                }
            }
        }
        started = ordered.size();
    }

    /**
     * Para los módulos arrancados en orden inverso; sigue aunque alguno falle.
     *
     * @throws ModuleException el primer fallo, con los demás suprimidos
     */
    public void stop(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        ModuleException first = null;
        for (int i = started - 1; i >= 0; i--) {
            Module m = ordered.get(i);
            if (m instanceof Stopper s) {
                try {
                    s.stop(ctx);
                } catch (RuntimeException e) {
                    ModuleException ex = new ModuleException("stopping", m.name(), e);
                    if (first == null) {
                        first = ex;
                    } else {
                        first.addSuppressed(ex);
                    }
                }
            }
        }
        started = 0;
        if (first != null) {
            throw first;
        }
    }
}
