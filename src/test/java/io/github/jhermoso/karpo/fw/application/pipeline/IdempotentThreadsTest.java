package io.github.jhermoso.karpo.fw.application.pipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Handler;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.testing.MemoryIdempotencyStore;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class IdempotentThreadsTest {

    private final AtomicInteger calls = new AtomicInteger();
    private final Handler<PipelineTest.OpenWidget, String> h = Handler.chain((ctx, c) -> {
        calls.incrementAndGet();
        return "opened " + c.name();
    }, Pipeline.idempotent(String.class, new MemoryIdempotencyStore(), Duration.ofHours(1)));

    @Test
    @Timeout(10)
    void sameKeyAndSameRequest() {
        PipelineTest.OpenWidget req = new PipelineTest.OpenWidget("A", Optional.of("k"));
        Threads.race(8, i -> assertEquals("opened A", h.handle(Context.root(), req)));
        int executed = calls.get();
        assertTrue(executed >= 1 && executed <= 8, "executions: " + executed);
        assertEquals("opened A", h.handle(Context.root(), req));
        assertEquals(executed, calls.get(), "a later call returns the stored result");
    }

    @Test
    @Timeout(10)
    void sameKeyWithDifferentRequestsExecutesOrRejects() {
        AtomicInteger rejected = new AtomicInteger();
        Threads.race(8, i -> {
            try {
                assertEquals("opened " + i, h.handle(Context.root(), new PipelineTest.OpenWidget(String.valueOf(i),
                        Optional.of("k"))));
            } catch (RuleViolationException e) {
                assertEquals(Optional.of(Pipeline.CODE_IDEMPOTENCY_KEY_REUSED), e.code());
                rejected.incrementAndGet();
            }
        });
        assertEquals(8, calls.get() + rejected.get());
    }

    @Test
    @Timeout(10)
    void differentKeysAllExecute() {
        Threads.race(8, i -> h.handle(Context.root(), new PipelineTest.OpenWidget("A", Optional.of("k" + i))));
        assertEquals(8, calls.get());
    }
}
