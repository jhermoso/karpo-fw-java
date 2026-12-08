package io.github.jhermoso.karpo.fw.application.hosting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.Module;
import io.github.jhermoso.karpo.fw.application.Starter;
import io.github.jhermoso.karpo.fw.application.Stopper;
import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class HostTest {

    record Mod(String name, List<String> dependencies, List<String> log, boolean failStart, boolean failStop)
            implements Module, Starter, Stopper {

        Mod(String name, List<String> log, String... deps) {
            this(name, List.of(deps), log, false, false);
        }

        @Override
        public void start(Context ctx) {
            if (failStart) {
                throw new IllegalStateException("boom");
            }
            log.add("start " + name);
        }

        @Override
        public void stop(Context ctx) {
            if (failStop) {
                throw new IllegalStateException("stuck " + name);
            }
            log.add("stop " + name);
        }
    }

    record Plain(String name, List<String> dependencies) implements Module {
    }

    @Nested
    class OrdersModulesByDependencies {

        @Test
        void startsInOrderAndStopsInReverse() {
            List<String> log = new ArrayList<>();
            Host host = Host.of(List.of(new Mod("ErpDetail", log, "ErpKernel"), new Mod("Fw", log),
                    new Mod("ErpKernel", log, "Fw"), new Plain("Zero", List.of())));
            host.start(Context.root());
            host.stop(Context.root());
            assertEquals(List.of("start Fw", "start ErpKernel", "start ErpDetail", "stop ErpDetail", "stop ErpKernel",
                    "stop Fw"), log);
            assertEquals(List.of("Fw", "ErpKernel", "ErpDetail", "Zero"),
                    host.modules().stream().map(Module::name).toList());
        }

        @Test
        void cycle() {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> Host.of(List.of(new Plain("A", List.of("B")), new Plain("B", List.of("A")))));
            assertEquals("module dependency cycle: [A B A]", e.getMessage());
        }

        @Test
        void unknownAndDuplicate() {
            assertEquals("module \"A\" depends on unknown module \"Missing\"", assertThrows(IllegalArgumentException.class,
                    () -> Host.of(List.of(new Plain("A", List.of("Missing"))))).getMessage());
            assertEquals("module \"A\" registered twice", assertThrows(IllegalArgumentException.class,
                    () -> Host.of(List.of(new Plain("A", List.of()), new Plain("A", List.of())))).getMessage());
        }

        @Test
        void startedModulesAreStoppedOnFailure() {
            List<String> log = new ArrayList<>();
            Host host = Host.of(List.of(new Mod("Fw", log),
                    new Mod("Bad", List.of("Fw"), log, true, false)));
            ModuleException e = assertThrows(ModuleException.class, () -> host.start(Context.root()));
            assertEquals("starting module \"Bad\": boom", e.getMessage());
            assertEquals("Bad", e.module());
            assertEquals(List.of("start Fw", "stop Fw"), log);
        }
    }

    @Test
    void stopFailuresAreReportedFirstWithTheRestSuppressed() {
        List<String> log = new ArrayList<>();
        Host host = Host.of(List.of(new Mod("A", List.of(), log, false, true), new Mod("B", List.of("A"), log, false, true),
                new Mod("C", List.of("B"), log, true, false)));
        ModuleException e = assertThrows(ModuleException.class, () -> host.start(Context.root()));
        assertEquals("starting module \"C\": boom", e.getMessage());
        assertEquals(2, e.getSuppressed().length);
        assertEquals("stopping module \"B\": stuck B", e.getSuppressed()[0].getMessage());
        assertEquals("stopping module \"A\": stuck A", e.getSuppressed()[1].getMessage());
        host.stop(Context.root()); // nada arrancado: no hace nada
    }

    @Test
    void independentModulesAndDependenciesGoInNameOrder() {
        Host host = Host.of(List.of(new Plain("X", List.of("Z", "Y")), new Plain("Z", List.of()), new Plain("Y", List.of()),
                new Plain("C", List.of()), new Plain("A", List.of())));
        assertEquals(List.of("A", "C", "Y", "Z", "X"), host.modules().stream().map(Module::name).toList());
        Host deps = Host.of(List.of(new Plain("A", List.of("Z", "Y")), new Plain("Z", List.of()), new Plain("Y", List.of())));
        assertEquals(List.of("Y", "Z", "A"), deps.modules().stream().map(Module::name).toList());
    }
}
