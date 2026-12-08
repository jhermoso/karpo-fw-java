package io.github.jhermoso.karpo.fw.application.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.Handler;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.log.Logger;
import io.github.jhermoso.karpo.fw.log.vanilla.VanillaLogger;
import io.github.jhermoso.karpo.fw.testing.CapturingLogger;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LoggingTest {

    record LoggedRename() {
    }

    private static void run(Context ctx, Logger logger) {
        Handler<LoggedRename, String> h = Handler.chain((c, in) -> "", Pipeline.logging(logger));
        h.handle(ctx, new LoggedRename());
    }

    private static int count(String s, String sub) {
        return s.split(java.util.regex.Pattern.quote(sub), -1).length - 1;
    }

    @Test
    void carriesTheCorrelationWithAnyLogger() {
        Context ctx = Contexts.withCorrelationId(Context.root(), "flow-42");
        CapturingLogger plain = new CapturingLogger();
        try (var _ = Log.setDefault(plain)) {
            run(ctx, Log.defaultLogger());
        }
        assertEquals(Optional.of("flow-42"), plain.entries().getFirst().attr("correlation_id"));

        StringBuilder enriched = new StringBuilder();
        run(ctx, VanillaLogger.json(enriched, Level.INFO));
        assertEquals(1, count(enriched.toString(), "\"correlation_id\""), enriched.toString());
        assertTrue(enriched.toString().contains("\"flow-42\""));
    }

    @Test
    void defaultPassesTheContextToTheProcessLogger() {
        StringBuilder buf = new StringBuilder();
        try (var _ = Log.setDefault(VanillaLogger.json(buf, Level.INFO))) {
            Context ctx = Contexts.withCausationId(Context.root(), "msg-7");
            Log.defaultLogger().with("relay", "outbox").withContext(ctx).warn("delivery failed");
        }
        String line = buf.toString().strip();
        assertEquals("\"msg-7\"", JsonTrees.at(line, "causation_id"));
        assertEquals("\"outbox\"", JsonTrees.at(line, "relay"));
    }

    @Test
    void takesTheCorrelationFromTheContext() {
        StringBuilder logs = new StringBuilder();
        run(Contexts.withCorrelationId(Context.root(), "flow-8"), VanillaLogger.json(logs, Level.INFO));
        assertEquals(1, count(logs.toString(), "\"correlation_id\":\"flow-8\""), logs.toString());
    }

    @Test
    void failuresAreLoggedAtWarnAndRethrown() {
        CapturingLogger logger = new CapturingLogger();
        IllegalStateException boom = new IllegalStateException("boom");
        Handler<LoggedRename, String> h = Handler.chain((c, in) -> {
            throw boom;
        }, Pipeline.logging(logger));
        assertEquals(boom, assertThrows(IllegalStateException.class, () -> h.handle(Context.root(), new LoggedRename())));
        assertEquals(1, logger.at(Level.WARN).size());
        assertEquals(Optional.of("boom"), logger.at(Level.WARN).getFirst().attr("error"));
        assertEquals(Optional.of(LoggedRename.class.getName()), logger.at(Level.WARN).getFirst().attr("request"));
    }
}
