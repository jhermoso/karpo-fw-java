package io.github.jhermoso.karpo.fw.messaging.inprocess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Go no trae pruebas del intermediario: éstas fijan lo que dice {@code broker.go}. */
class BrokerTest {

    private static final Context CTX = Context.root();

    static Envelope envelope(String id, String type) {
        return new Envelope(id.isEmpty() ? Optional.empty() : Optional.of(id), type, "sales", Optional.empty(),
                Instant.parse("2026-01-02T03:04:05Z"), Optional.empty(), Optional.empty(), RawJson.of("{}"));
    }

    @Test
    void deliversByTypeAndToThoseWithoutTypes() {
        Broker broker = new Broker();
        List<String> calls = new ArrayList<>();
        broker.subscribe("all", (ctx, env) -> calls.add("all:" + env.id().orElse("")));
        broker.subscribe("orders", (ctx, env) -> calls.add("orders:" + env.id().orElse("")), "order.placed", "order.paid");
        broker.subscribe("parties", (ctx, env) -> calls.add("parties:" + env.id().orElse("")), "party.created");

        broker.send(CTX, List.of(envelope("m-1", "order.paid"), envelope("m-2", "party.created"),
                envelope("m-3", "other")));

        assertEquals(List.of("all:m-1", "orders:m-1", "all:m-2", "parties:m-2", "all:m-3"), calls);
        broker.send(CTX, List.of());
        assertEquals(5, calls.size());
    }

    @Test
    void passesTheContextAndDoesNotLookAtIt() {
        Broker broker = new Broker();
        List<Context> seen = new ArrayList<>();
        broker.subscribe("c", (ctx, env) -> seen.add(ctx));
        try (Context.Cancelable scope = CTX.withCancel()) {
            scope.cancel();
            broker.send(scope.context(), List.of(envelope("m-1", "t")));
            assertSame(scope.context(), seen.get(0));
        }
    }

    @Test
    void unsubscribingRemovesEverySubscriptionOfThatConsumer() {
        Broker broker = new Broker();
        List<String> calls = new ArrayList<>();
        Subscription first = broker.subscribe("orders", (ctx, env) -> calls.add("a"), "order.placed");
        broker.subscribe("orders", (ctx, env) -> calls.add("b"));
        broker.subscribe("other", (ctx, env) -> calls.add("c"));

        first.unsubscribe();
        broker.send(CTX, List.of(envelope("m-1", "order.placed")));
        assertEquals(List.of("c"), calls);
        first.unsubscribe();
        broker.send(CTX, List.of(envelope("m-2", "order.placed")));
        assertEquals(List.of("c", "c"), calls);
    }

    @Test
    void theTypesGivenAreCopied() {
        Broker broker = new Broker();
        List<String> calls = new ArrayList<>();
        String[] types = {"order.placed"};
        broker.subscribe("orders", (ctx, env) -> calls.add(env.type()), types);
        types[0] = "other";
        broker.send(CTX, List.of(envelope("m-1", "order.placed"), envelope("m-2", "other")));
        assertEquals(List.of("order.placed"), calls);
    }

    @Test
    void everyFailureIsWrappedAndTheFirstIsThrownWithTheOthersSuppressed() {
        Broker broker = new Broker();
        List<String> calls = new ArrayList<>();
        IllegalStateException boom = new IllegalStateException("boom");
        broker.subscribe("billing", (ctx, env) -> {
            throw boom;
        });
        broker.subscribe("audit", (ctx, env) -> calls.add(env.id().orElse("none")));
        broker.subscribe("stock", (ctx, env) -> {
            throw new IllegalArgumentException("no stock");
        }, "order.placed");

        DeliveryException thrown = assertThrows(DeliveryException.class,
                () -> broker.send(CTX, List.of(envelope("m-1", "order.placed"), envelope("", "order.paid"))));

        assertEquals("consumer billing, message m-1 (order.placed): boom", thrown.getMessage());
        assertSame(boom, thrown.getCause());
        Throwable[] suppressed = thrown.getSuppressed();
        assertEquals(2, suppressed.length);
        assertEquals("consumer stock, message m-1 (order.placed): no stock", suppressed[0].getMessage());
        assertEquals(IllegalArgumentException.class, suppressed[0].getCause().getClass());
        assertEquals("consumer billing, message  (order.paid): boom", suppressed[1].getMessage());
        // Un fallo no impide entregar a los demás ni los sobres siguientes.
        assertEquals(List.of("m-1", "none"), calls);
    }

    @Test
    void rejectsNulls() {
        Broker broker = new Broker();
        assertThrows(NullPointerException.class, () -> broker.subscribe(null, (ctx, env) -> { }));
        assertThrows(NullPointerException.class, () -> broker.subscribe("c", null));
    }

    @Test
    void aHandlerMaySubscribeWhileHandling() {
        Broker broker = new Broker();
        List<String> calls = new ArrayList<>();
        broker.subscribe("first", (ctx, env) -> broker.subscribe("late", (c, e) -> calls.add("late")));
        broker.send(CTX, List.of(envelope("m-1", "t")));
        assertEquals(List.of(), calls);
        broker.send(CTX, List.of(envelope("m-2", "t")));
        assertEquals(List.of("late"), calls);
    }
}
