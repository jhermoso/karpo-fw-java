package io.github.jhermoso.karpo.fw.application.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.OutboxMessage;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.log.Level;
import io.github.jhermoso.karpo.fw.log.Log;
import io.github.jhermoso.karpo.fw.log.vanilla.VanillaLogger;
import io.github.jhermoso.karpo.fw.testing.MemoryOutbox;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class RelayLogTest {

    private static Relay failingRelay(Relay.Options options) {
        MemoryOutbox store = new MemoryOutbox(new MemoryStore());
        store.append(Context.root(), List.of(new OutboxMessage("m-1", "widget.renamed", Optional.empty(),
                Optional.empty(), OptionalLong.empty(), RawJson.of("{}"), Instant.now(), Optional.of("flow-9"),
                Optional.of("cmd-3"), 0, Optional.empty())));
        return Relay.forwarder(store, (ctx, m) -> {
            throw new IllegalStateException("broker unreachable");
        }, options);
    }

    @Test
    void isNotSilentByDefault() {
        StringBuilder buf = new StringBuilder();
        try (var _ = Log.setDefault(VanillaLogger.text(buf, Level.INFO))) {
            assertEquals(0, failingRelay(Relay.Options.DEFAULTS).relayOnce(Context.root()));
        }
        String out = buf.toString();
        for (String want : List.of("outbox delivery failed", "message_id=m-1", "event_type=widget.renamed",
                "correlation_id=flow-9", "causation_id=cmd-3", "attempt=1", "broker unreachable")) {
            assertTrue(out.contains(want), "the default logger must report " + want + ":\n" + out);
        }
    }

    @Test
    void canBeSilencedOnPurpose() {
        StringBuilder buf = new StringBuilder();
        try (var _ = Log.setDefault(VanillaLogger.text(buf, Level.INFO))) {
            failingRelay(Relay.Options.DEFAULTS.withLogger(Log.discard())).relayOnce(Context.root());
        }
        assertEquals("", buf.toString());
    }
}
