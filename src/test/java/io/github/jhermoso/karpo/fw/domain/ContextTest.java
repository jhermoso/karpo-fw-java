package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.testing.Threads;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class ContextTest {

    private static final Context.Key<String> ACTOR = Context.Key.of("actor");
    private static final Context.Key<Integer> DEPTH = Context.Key.of("depth");

    @Test
    void rootIsEmptyAndShared() {
        assertSame(Context.root(), Context.root());
        assertEquals(Optional.empty(), Context.root().get(ACTOR));
    }

    @Test
    void derivingDoesNotAlterTheOriginal() {
        Context parent = Context.root().with(ACTOR, "ana");
        Context child = parent.with(DEPTH, 1);
        assertNotSame(parent, child);
        assertEquals(Optional.of("ana"), parent.get(ACTOR));
        assertEquals(Optional.empty(), parent.get(DEPTH), "the parent does not see the child's value");
        assertEquals(Optional.of("ana"), child.get(ACTOR), "the child looks towards the root");
        assertEquals(Optional.of(1), child.get(DEPTH));
        assertEquals(Optional.empty(), Context.root().get(ACTOR), "the root never changes");
    }

    @Test
    void aValueRedefinedInAChildShadowsTheParent() {
        Context parent = Context.root().with(ACTOR, "ana");
        Context child = parent.with(DEPTH, 1).with(ACTOR, "luis");
        assertEquals(Optional.of("luis"), child.get(ACTOR));
        assertEquals(Optional.of("ana"), parent.get(ACTOR));
        assertEquals(Optional.of(1), child.get(DEPTH));
    }

    @Test
    void twoKeysWithTheSameNameAreDifferentKeys() {
        Context.Key<String> other = Context.Key.of("actor");
        assertNotEquals(ACTOR, other);
        Context ctx = Context.root().with(ACTOR, "ana");
        assertEquals(Optional.empty(), ctx.get(other));
        assertEquals("actor", other.name());
        assertEquals("actor", other.toString());
    }

    @Test
    void nullsAreRejected() {
        assertThrows(NullPointerException.class, () -> Context.root().with(null, "x"));
        assertThrows(NullPointerException.class, () -> Context.root().with(ACTOR, null));
        assertThrows(NullPointerException.class, () -> Context.root().get(null));
        assertThrows(NullPointerException.class, () -> Context.Key.of(null));
    }

    @Test
    void withoutHidesTheValueOfAnAncestor() {
        Context parent = Context.root().with(ACTOR, "ana").with(DEPTH, 1);
        Context child = parent.without(ACTOR);
        assertEquals(Optional.empty(), child.get(ACTOR));
        assertEquals(Optional.of(1), child.get(DEPTH), "other keys are untouched");
        assertEquals(Optional.of("ana"), parent.get(ACTOR), "the parent does not change");
        assertEquals(Optional.of("luis"), child.with(ACTOR, "luis").get(ACTOR), "it can be set again");
        assertEquals(Optional.empty(), Context.root().without(ACTOR).get(ACTOR));
        assertThrows(NullPointerException.class, () -> Context.root().without(null));
    }

    @Test
    void aPlainContextNeverEnds() throws InterruptedException {
        Context ctx = Context.root().with(ACTOR, "ana");
        assertFalse(ctx.isDone());
        ctx.throwIfDone();
        assertEquals(Optional.empty(), ctx.remaining());
        long before = System.nanoTime();
        assertFalse(ctx.awaitDone(Duration.ofMillis(30)), "it sleeps and says it is not done");
        assertTrue(System.nanoTime() - before >= Duration.ofMillis(25).toNanos(), "it really waits");
        assertFalse(ctx.awaitDone(Duration.ZERO));
        assertFalse(ctx.awaitDone(Duration.ofSeconds(-1)));
        assertThrows(NullPointerException.class, () -> ctx.awaitDone(null));
        assertThrows(NullPointerException.class, () -> ctx.withTimeout(null));
    }

    @Test
    void cancelEndsTheContextAndItsValuesRemain() {
        Context base = Context.root().with(ACTOR, "ana");
        try (Context.Cancelable c = base.withCancel()) {
            Context ctx = c.context();
            assertEquals(Optional.of("ana"), ctx.get(ACTOR));
            assertFalse(ctx.isDone());
            ctx.throwIfDone();
            assertEquals(Optional.empty(), ctx.remaining(), "no deadline");
            c.cancel();
            assertTrue(ctx.isDone());
            CanceledException e = assertThrows(CanceledException.class, ctx::throwIfDone);
            assertEquals("context canceled", e.getMessage());
            assertNull(e.getCause());
            c.cancel(); // idempotente
            assertTrue(ctx.isDone());
            assertTrue(ctx.with(DEPTH, 1).isDone(), "a value child shares the scope");
            assertTrue(ctx.without(ACTOR).isDone());
            assertFalse(base.isDone(), "the parent is not affected");
        }
    }

    @Test
    void cancellingTheParentCancelsTheChildrenButNotTheOtherWayRound() {
        try (Context.Cancelable parent = Context.root().withCancel();
                Context.Cancelable child = parent.context().with(ACTOR, "ana").withCancel();
                Context.Cancelable grandchild = child.context().withCancel();
                Context.Cancelable sibling = parent.context().withCancel()) {
            grandchild.cancel();
            assertTrue(grandchild.context().isDone());
            assertFalse(child.context().isDone());
            assertFalse(parent.context().isDone());
            child.cancel();
            assertFalse(sibling.context().isDone());
            assertFalse(parent.context().isDone());
            parent.cancel();
            assertTrue(sibling.context().isDone());
            assertThrows(CanceledException.class, sibling.context()::throwIfDone);
        }
    }

    @Test
    void aChildOfAFinishedContextIsBornFinished() {
        try (Context.Cancelable parent = Context.root().withCancel()) {
            parent.cancel();
            try (Context.Cancelable child = parent.context().withCancel();
                    Context.Cancelable timed = parent.context().withTimeout(Duration.ofHours(1))) {
                assertTrue(child.context().isDone());
                assertThrows(CanceledException.class, child.context()::throwIfDone);
                assertThrows(CanceledException.class, timed.context()::throwIfDone);
            }
        }
        try (Context.Cancelable parent = Context.root().withTimeout(Duration.ZERO);
                Context.Cancelable child = parent.context().withCancel()) {
            assertThrows(DeadlineExceededException.class, child.context()::throwIfDone);
        }
    }

    @Test
    void closeCancelsAndReleasesFromTheParent() {
        try (Context.Cancelable parent = Context.root().withCancel()) {
            Context.Cancelable child = parent.context().withCancel();
            child.close();
            assertTrue(child.context().isDone());
            assertThrows(CanceledException.class, child.context()::throwIfDone);
            child.close(); // idempotente
            assertFalse(parent.context().isDone());
            parent.cancel(); // el hijo ya no está apuntado: no pasa nada
            assertTrue(parent.context().isDone());
        }
        Context.Cancelable alone = Context.root().withCancel();
        alone.close();
        assertTrue(alone.context().isDone());
    }

    @Test
    @Timeout(10)
    void awaitDoneStopsAtMaxWhenTheDeadlineIsFurther() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofHours(1))) {
            long before = System.nanoTime();
            assertFalse(c.context().awaitDone(Duration.ofMillis(30)));
            long elapsed = System.nanoTime() - before;
            assertTrue(elapsed >= Duration.ofMillis(30).toNanos() && elapsed < Duration.ofSeconds(5).toNanos(),
                    Duration.ofNanos(elapsed).toString());
            assertFalse(c.context().isDone(), "the context is still alive");
            assertTrue(c.context().remaining().orElseThrow().compareTo(Duration.ofMinutes(59)) > 0);
        }
    }

    @Test
    void aDeadlineEndsTheContextByItself() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofMillis(40))) {
            Context ctx = c.context();
            assertFalse(ctx.isDone());
            Duration left = ctx.remaining().orElseThrow();
            assertTrue(left.compareTo(Duration.ZERO) > 0 && left.compareTo(Duration.ofMillis(40)) <= 0, left.toString());
            long before = System.nanoTime();
            assertTrue(ctx.awaitDone(Duration.ofSeconds(5)), "it waits only until the deadline");
            long elapsed = System.nanoTime() - before;
            assertTrue(elapsed < Duration.ofSeconds(2).toNanos(), Duration.ofNanos(elapsed).toString());
            assertTrue(ctx.isDone());
            DeadlineExceededException e = assertThrows(DeadlineExceededException.class, ctx::throwIfDone);
            assertEquals("context deadline exceeded", e.getMessage());
            assertEquals(Optional.of(Duration.ZERO), ctx.remaining());
            c.cancel();
            assertThrows(DeadlineExceededException.class, ctx::throwIfDone, "the cause does not change");
        }
    }

    @Test
    void aNonPositiveTimeoutIsBornExpired() {
        for (Duration d : new Duration[] {Duration.ZERO, Duration.ofSeconds(-3)}) {
            try (Context.Cancelable c = Context.root().withTimeout(d)) {
                assertTrue(c.context().isDone());
                assertThrows(DeadlineExceededException.class, c.context()::throwIfDone);
                assertEquals(Optional.of(Duration.ZERO), c.context().remaining());
            }
        }
    }

    @Test
    void cancelAfterTheDeadlinePassedUnnoticedIsStillADeadline() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofMillis(1))) {
            Thread.sleep(20);
            c.cancel();
            assertThrows(DeadlineExceededException.class, c.context()::throwIfDone);
        }
    }

    @Test
    void theFirstLookAfterTheDeadlineSeesIt() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofMillis(1))) {
            Thread.sleep(20);
            assertThrows(DeadlineExceededException.class, c.context()::throwIfDone);
        }
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofMillis(1))) {
            Thread.sleep(20);
            assertTrue(c.context().isDone());
        }
    }

    @Test
    void cancelBeforeTheDeadlineIsACancellationForEver() {
        try (Context.Cancelable c = Context.root().withTimeout(Duration.ofHours(1))) {
            c.cancel();
            assertThrows(CanceledException.class, c.context()::throwIfDone);
            assertTrue(c.context().remaining().orElseThrow().compareTo(Duration.ofMinutes(59)) > 0);
        }
    }

    @Test
    void theEffectiveDeadlineIsTheEarliest() {
        try (Context.Cancelable parent = Context.root().withTimeout(Duration.ofMillis(200));
                Context.Cancelable longer = parent.context().withTimeout(Duration.ofHours(1));
                Context.Cancelable shorter = parent.context().withTimeout(Duration.ofMillis(20));
                Context.Cancelable plain = parent.context().withCancel()) {
            assertTrue(longer.context().remaining().orElseThrow().compareTo(Duration.ofMillis(200)) <= 0);
            assertTrue(shorter.context().remaining().orElseThrow().compareTo(Duration.ofMillis(20)) <= 0);
            assertTrue(plain.context().remaining().orElseThrow().compareTo(Duration.ofMillis(200)) <= 0,
                    "a cancel scope inherits the deadline");
            assertTrue(plain.context().remaining().orElseThrow().compareTo(Duration.ofMillis(100)) > 0);
        }
        try (Context.Cancelable parent = Context.root().withCancel();
                Context.Cancelable child = parent.context().withTimeout(Duration.ofHours(1))) {
            assertEquals(Optional.empty(), parent.context().remaining());
            assertTrue(child.context().remaining().orElseThrow().compareTo(Duration.ofMinutes(59)) > 0);
        }
        try (Context.Cancelable huge = Context.root().withTimeout(Duration.ofSeconds(Long.MAX_VALUE))) {
            assertFalse(huge.context().isDone(), "a huge timeout does not overflow");
        }
    }

    @Test
    void awaitDoneGivesUpAfterMax() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withCancel()) {
            long before = System.nanoTime();
            assertFalse(c.context().awaitDone(Duration.ofMillis(30)));
            assertTrue(System.nanoTime() - before >= Duration.ofMillis(25).toNanos());
            assertFalse(c.context().awaitDone(Duration.ZERO));
            c.cancel();
            assertTrue(c.context().awaitDone(Duration.ZERO));
            assertTrue(c.context().awaitDone(Duration.ofHours(1)), "returns at once when already done");
        }
    }

    @Test
    @Timeout(10)
    void awaitDoneIsWokenByACancelFromAnotherThread() throws InterruptedException {
        try (Context.Cancelable parent = Context.root().withCancel();
                Context.Cancelable child = parent.context().withCancel()) {
            CountDownLatch waiting = new CountDownLatch(1);
            AtomicBoolean result = new AtomicBoolean();
            Thread waiter = new Thread(() -> {
                waiting.countDown();
                try {
                    result.set(child.context().awaitDone(Duration.ofMinutes(5)));
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
            });
            waiter.start();
            waiting.await();
            parent.cancel(); // se propaga al hijo y despierta a quien espera
            waiter.join();
            assertTrue(result.get());
        }
    }

    @Test
    @Timeout(10)
    void awaitDoneThrowsWhenTheThreadIsInterrupted() throws InterruptedException {
        try (Context.Cancelable c = Context.root().withCancel()) {
            AtomicReference<Throwable> seen = new AtomicReference<>();
            CountDownLatch waiting = new CountDownLatch(1);
            Thread waiter = new Thread(() -> {
                waiting.countDown();
                try {
                    c.context().awaitDone(Duration.ofMinutes(5));
                } catch (InterruptedException e) {
                    seen.set(e);
                }
            });
            waiter.start();
            waiting.await();
            waiter.interrupt();
            waiter.join();
            assertTrue(seen.get() instanceof InterruptedException);
            assertFalse(c.context().isDone());
        }
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> Context.root().awaitDone(Duration.ofMinutes(5)));
        assertFalse(Thread.interrupted(), "the flag was consumed by the exception");
    }

    @Test
    @Timeout(10)
    void manyThreadsCancelAndObserveTheSameCause() {
        for (int round = 0; round < 50; round++) {
            try (Context.Cancelable parent = Context.root().withCancel()) {
                Context.Cancelable[] children = new Context.Cancelable[8];
                Threads.race(8, i -> {
                    if (i % 2 == 0) {
                        parent.cancel();
                    }
                    children[i] = parent.context().withCancel();
                });
                parent.cancel();
                for (Context.Cancelable child : children) {
                    assertThrows(CanceledException.class, child.context()::throwIfDone);
                    child.close();
                }
            }
        }
    }

    @Test
    void theCanceledExceptionCanCarryACause() {
        InterruptedException cause = new InterruptedException("stop");
        CanceledException e = new CanceledException(cause);
        assertEquals("context canceled", e.getMessage());
        assertSame(cause, e.getCause());
        ContextDoneException done = e;
        assertTrue(done instanceof RuntimeException);
    }

    @Test
    void closeReleasesTheChildFromItsParentButCancelDoesNot() {
        try (Context.Cancelable parent = Context.root().withCancel()) {
            Context.Cancelable kept = parent.context().withCancel();
            Context.Cancelable released = parent.context().withCancel();
            assertEquals(2, parent.context().retainedChildren());
            kept.cancel();
            released.close();
            assertEquals(1, parent.context().retainedChildren());
            assertEquals(0, Context.root().retainedChildren());
        }
    }

    @Test
    void cancelWakesAWaiterAtOnce() throws Exception {
        Context.Cancelable c = Context.root().withCancel();
        java.util.concurrent.CompletableFuture<Long> waited = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            try {
                assertTrue(c.context().awaitDone(java.time.Duration.ofSeconds(30)));
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return System.nanoTime() - start;
        });
        Thread.sleep(100);
        c.cancel();
        long elapsed = waited.get(20, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(elapsed < java.time.Duration.ofSeconds(10).toNanos(), "woke after " + elapsed + " ns");
    }

    @Test
    void expiredIncludesTheExactInstantAndSurvivesWrapAround() {
        assertTrue(Context.expired(5, 5));
        assertFalse(Context.expired(5, 4));
        assertTrue(Context.expired(5, 6));
        assertFalse(Context.expired(Long.MIN_VALUE + 1, Long.MAX_VALUE)); // nanoTime da la vuelta
    }
}
