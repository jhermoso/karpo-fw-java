package io.github.jhermoso.karpo.fw.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.testing.CapturingLogger;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogTest {

    private static final Context.Key<String> KEY = Context.Key.of("test");

    /** Lo que llega al registrador «karpo» del JDK, para no escribir en la consola de la construcción. */
    private static final List<String> JDK = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.logging.Logger JUL = java.util.logging.Logger.getLogger("karpo");

    @org.junit.jupiter.api.BeforeAll
    static void captureTheJdkLogger() {
        JUL.setUseParentHandlers(false);
        JUL.setLevel(java.util.logging.Level.ALL);
        JUL.addHandler(new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord r) {
                JDK.add(r.getLevel() + " " + r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    @org.junit.jupiter.api.BeforeEach
    void forget() {
        JDK.clear();
        JUL.setLevel(java.util.logging.Level.ALL);
    }

    @Test
    void levelsAreOrderedBySeverity() {
        assertEquals(List.of(Level.DEBUG, Level.INFO, Level.WARN, Level.ERROR), List.of(Level.values()));
    }

    @Test
    void defaultLoggerForwardsToTheCurrentTargetOnEveryCall() {
        Logger logger = Log.defaultLogger().with("a", 1); // se pide antes de cambiar el destino
        CapturingLogger first = new CapturingLogger();
        CapturingLogger second = new CapturingLogger();
        try (Log.Restore _ = Log.setDefault(first)) {
            logger.debug("d", "b", 2);
            logger.info("i");
            try (Log.Restore _ = Log.setDefault(second)) {
                logger.warn("w");
                logger.error("e", "c", 3);
            }
            logger.info("back");
        }
        logger.info("to the system logger");
        assertEquals(List.of("INFO to the system logger a=1"), JDK);
        assertEquals(List.of("d", "i", "back"), first.messages());
        assertEquals(List.of("w", "e"), second.messages());
        assertEquals(List.of(Level.DEBUG, Level.INFO, Level.INFO), first.entries().stream().map(e -> e.level()).toList());
        assertEquals(List.of(Level.WARN, Level.ERROR), second.entries().stream().map(e -> e.level()).toList());
        assertEquals(List.of("a", 1, "b", 2), first.entries().get(0).args());
        assertEquals(List.of("a", 1), first.entries().get(1).args());
        assertEquals(List.of("a", 1, "c", 3), second.entries().get(1).args());
    }

    @Test
    void defaultLoggerPassesItsContext() {
        CapturingLogger target = new CapturingLogger();
        Context ctx = Context.root().with(KEY, "v");
        try (Log.Restore _ = Log.setDefault(target)) {
            Log.defaultLogger().info("plain");
            Log.defaultLogger().with("k", "v").withContext(ctx).with("z", 0).info("with context");
        }
        assertSame(Context.root(), target.entries().get(0).context());
        assertSame(ctx, target.entries().get(1).context());
        assertEquals(List.of("k", "v", "z", 0), target.entries().get(1).args());
        assertThrows(NullPointerException.class, () -> Log.defaultLogger().withContext(null));
        assertThrows(NullPointerException.class, () -> Log.setDefault(null));
    }

    @Test
    void discardWritesNothingAndReturnsItself() {
        Logger discard = Log.discard();
        discard.debug("d");
        discard.info("i");
        discard.warn("w");
        discard.error("e");
        assertSame(discard, discard.with("a", 1));
        assertSame(discard, discard.withContext(Context.root()));
        assertSame(discard, Log.discard());
    }

    @Test
    void systemLoggerComposesTheLine() {
        assertEquals("msg", SystemLogger.line("msg", new Object[0]));
        assertEquals("msg a=1 b=two", SystemLogger.line("msg", new Object[] {"a", 1, "b", "two"}));
        assertEquals("msg a=1 !BADKEY=odd", SystemLogger.line("msg", new Object[] {"a", 1, "odd"}));
    }

    @Test
    void systemLoggerKeepsItsAttributesAndIgnoresTheContext() {
        SystemLogger base = new SystemLogger(List.of());
        Logger with = base.with("a", 1).with("b", 2);
        assertEquals(new SystemLogger(List.of("a", 1, "b", 2)), with);
        assertSame(with, with.withContext(Context.root()));
        with.debug("d");
        with.info("i", "k", "v");
        with.warn("w");
        with.error("e");
        assertEquals(List.of("FINE d a=1 b=2", "INFO i a=1 b=2 k=v", "WARNING w a=1 b=2", "SEVERE e a=1 b=2"), JDK);
        assertTrue(base.args().isEmpty());
        JDK.clear();
        JUL.setLevel(java.util.logging.Level.WARNING); // lo que el JDK no va a escribir no se compone
        with.info(null, new Object() {
            @Override
            public String toString() {
                throw new IllegalStateException("must not be rendered");
            }
        }, 1);
        with.warn("w");
        assertEquals(List.of("WARNING w a=1 b=2"), JDK);
    }
}
