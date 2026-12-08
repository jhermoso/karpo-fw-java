package io.github.jhermoso.karpo.fw.events.inprocess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.CanceledException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.events.Events;
import io.github.jhermoso.karpo.fw.events.TestEvents.OrderPlaced;
import io.github.jhermoso.karpo.fw.events.TestEvents.PartyCreated;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BusTest {

    private static final Context CTX = Context.root();

    /** {@code TestBus_TypedSubscribeAndUnsubscribe}. */
    @Test
    void typedSubscribeAndUnsubscribe() {
        Bus bus = new Bus();
        List<String> received = new ArrayList<>();
        Subscription subscription =
                Events.subscribe(bus, PartyCreated.TYPE, PartyCreated.class, (ctx, e) -> received.add(e.name()));

        bus.publish(CTX, new PartyCreated(EventMeta.create(), "Acme"));
        bus.publish(CTX, new OrderPlaced(EventMeta.create()));
        assertEquals(List.of("Acme"), received);

        subscription.unsubscribe();
        bus.publish(CTX, new PartyCreated(EventMeta.create(), "Other"));
        assertEquals(List.of("Acme"), received);
        subscription.unsubscribe(); // darse de baja dos veces no hace nada
    }

    /** {@code TestBus_WildcardAndJoinedErrors}. */
    @Test
    void wildcardAndJoinedErrors() {
        Bus bus = new Bus();
        List<String> order = new ArrayList<>();
        bus.subscribe(Events.WILDCARD, (ctx, e) -> order.add("wildcard"));
        IllegalStateException boom = new IllegalStateException("handler failed");
        IllegalStateException second = new IllegalStateException("second failure");
        bus.subscribe("order.placed", (ctx, e) -> {
            order.add("typed");
            throw boom;
        });
        bus.subscribe("order.placed", (ctx, e) -> {
            throw second;
        });
        bus.subscribe("order.placed", (ctx, e) -> {
            throw boom; // el mismo fallo otra vez: no se suprime a sí mismo
        });

        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, () -> bus.publish(CTX, new OrderPlaced(EventMeta.create())));

        assertSame(boom, thrown);
        assertEquals(List.of(second), List.of(thrown.getSuppressed()));
        // Primero los del tipo, después el comodín; un fallo no impide llamar a los demás.
        assertEquals(List.of("typed", "wildcard"), order);
    }

    /** {@code TestBus_ContextCancelled}. */
    @Test
    void contextCancelled() {
        Bus bus = new Bus();
        List<String> calls = new ArrayList<>();
        try (Context.Cancelable scope = CTX.withCancel()) {
            bus.subscribe("order.placed", (ctx, e) -> {
                calls.add("first");
                scope.cancel();
                throw new IllegalStateException("discarded");
            });
            bus.subscribe("order.placed", (ctx, e) -> calls.add("second"));
            CanceledException e = assertThrows(CanceledException.class,
                    () -> bus.publish(scope.context(), new OrderPlaced(EventMeta.create())));
            assertEquals(0, e.getSuppressed().length);
            assertEquals(List.of("first"), calls);
            // Ya cancelado, no se llama a nadie.
            assertThrows(CanceledException.class,
                    () -> bus.publish(scope.context(), new OrderPlaced(EventMeta.create())));
            assertEquals(List.of("first"), calls);
        }
    }

    @Test
    void aCancelledContextWithoutSubscribersIsNotLookedAt() {
        Bus bus = new Bus();
        try (Context.Cancelable scope = CTX.withCancel()) {
            scope.cancel();
            bus.publish(scope.context(), new OrderPlaced(EventMeta.create()));
        }
    }

    @Test
    void rejectsNulls() {
        Bus bus = new Bus();
        assertThrows(NullPointerException.class, () -> bus.publish(CTX, null));
        assertThrows(NullPointerException.class, () -> bus.subscribe(null, (ctx, e) -> { }));
        assertThrows(NullPointerException.class, () -> bus.subscribe("t", null));
    }

    @Test
    void aHandlerMaySubscribeAndUnsubscribeWhileHandling() {
        Bus bus = new Bus();
        List<String> calls = new ArrayList<>();
        Subscription[] own = new Subscription[1];
        own[0] = bus.subscribe("order.placed", (ctx, e) -> {
            calls.add("once");
            own[0].unsubscribe();
            bus.subscribe("order.placed", (c, x) -> calls.add("late"));
        });
        bus.publish(CTX, new OrderPlaced(EventMeta.create()));
        assertEquals(List.of("once"), calls);
        bus.publish(CTX, new OrderPlaced(EventMeta.create()));
        assertEquals(List.of("once", "late"), calls);
    }

    @Test
    void unsubscribingRemovesOnlyThatSubscription() {
        Bus bus = new Bus();
        List<String> calls = new ArrayList<>();
        Subscription a = bus.subscribe("order.placed", (ctx, e) -> calls.add("a"));
        bus.subscribe("order.placed", (ctx, e) -> calls.add("b"));
        Subscription c = bus.subscribe("order.placed", (ctx, e) -> calls.add("c"));
        a.unsubscribe();
        c.unsubscribe();
        bus.publish(CTX, new OrderPlaced(EventMeta.create()));
        assertEquals(List.of("b"), calls);
    }
}
