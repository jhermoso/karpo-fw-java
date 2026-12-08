package io.github.jhermoso.karpo.fw.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.Subscription;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UnsupportedException;
import io.github.jhermoso.karpo.fw.events.TestEvents.OrderPlaced;
import io.github.jhermoso.karpo.fw.events.TestEvents.PartyCreated;
import io.github.jhermoso.karpo.fw.events.TestEvents.Shapeless;
import io.github.jhermoso.karpo.fw.events.inprocess.Bus;
import io.github.jhermoso.karpo.fw.json.JsonCodecException;
import io.github.jhermoso.karpo.fw.testing.Threads;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegistryTest {

    /** {@code TestRegistry_RoundTrip}. */
    @Test
    void roundTrip() {
        Registry registry = new Registry();
        registry.register(PartyCreated.TYPE, PartyCreated.class);
        PartyCreated original = new PartyCreated(EventMeta.create(), "Acme");
        RawJson payload = Registry.encode(original);

        Event decoded = registry.decode("party.created", payload);

        assertEquals(original, decoded);
        assertEquals(original.meta().eventId(), decoded.meta().eventId());
        UnsupportedException unknown =
                assertThrows(UnsupportedException.class, () -> registry.decode("unknown", payload));
        assertEquals("unsupported: event type \"unknown\" is not registered", unknown.getMessage());
    }

    @Test
    void aMismatchedRegistrationIsDetectedWhenDecoding() {
        Registry registry = new Registry();
        registry.register("order.placed", PartyCreated.class);
        RawJson payload = Registry.encode(new PartyCreated(EventMeta.create(), "Acme"));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> registry.decode("order.placed", payload));
        assertEquals("events: " + PartyCreated.class.getName()
                + " is registered as \"order.placed\" but declares \"party.created\"", e.getMessage());
    }

    @Test
    void aLaterRegistrationReplacesTheEarlierOne() {
        Registry registry = new Registry();
        registry.register(OrderPlaced.TYPE, PartyCreated.class);
        registry.register(OrderPlaced.TYPE, OrderPlaced.class);
        OrderPlaced original = new OrderPlaced(EventMeta.create());
        assertEquals(original, registry.decode(OrderPlaced.TYPE, Registry.encode(original)));
    }

    @Test
    void aClassWithoutJsonShapeIsRejectedWhenRegistering() {
        Registry registry = new Registry();
        JsonCodecException e =
                assertThrows(JsonCodecException.class, () -> registry.register("test.shapeless", Shapeless.class));
        assertTrue(e.getMessage().contains("Thread"), e.getMessage());
        assertThrows(UnsupportedException.class, () -> registry.decode("test.shapeless", RawJson.of("{}")));
        assertThrows(NullPointerException.class, () -> registry.register(null, PartyCreated.class));
    }

    @Test
    void registeringWhileDecodingIsSafe() {
        Registry registry = new Registry();
        registry.register(PartyCreated.TYPE, PartyCreated.class);
        PartyCreated original = new PartyCreated(EventMeta.create(), "Acme");
        RawJson payload = Registry.encode(original);
        Threads.race(8, i -> {
            for (int j = 0; j < 200; j++) {
                if (i % 2 == 0) {
                    registry.register("type-" + i + "-" + j, OrderPlaced.class);
                    registry.register(PartyCreated.TYPE, PartyCreated.class);
                } else {
                    assertEquals(original, registry.decode(PartyCreated.TYPE, payload));
                }
            }
        });
        OrderPlaced order = new OrderPlaced(EventMeta.create());
        IllegalStateException mismatch = assertThrows(IllegalStateException.class,
                () -> registry.decode("type-6-199", Registry.encode(order)));
        assertTrue(mismatch.getMessage().contains("type-6-199"));
    }

    @Test
    void typedSubscriptionRejectsAnEventOfAnotherClass() {
        Bus bus = new Bus();
        List<String> received = new ArrayList<>();
        Subscription s = Events.subscribe(bus, OrderPlaced.TYPE, PartyCreated.class, (ctx, e) -> received.add(e.name()));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> bus.publish(Context.root(), new OrderPlaced(EventMeta.create())));
        assertEquals("events: handler for order.placed received " + OrderPlaced.class.getName(), e.getMessage());
        assertEquals(List.of(), received);
        s.unsubscribe();
        bus.publish(Context.root(), new OrderPlaced(EventMeta.create()));
        assertEquals("*", Events.WILDCARD);
        assertThrows(NullPointerException.class, () -> Events.subscribe(bus, null, PartyCreated.class, (c, x) -> { }));
        assertThrows(NullPointerException.class, () -> Events.subscribe(bus, "t", null, (c, x) -> { }));
        assertThrows(NullPointerException.class, () -> Events.subscribe(bus, "t", PartyCreated.class, null));
    }

    @Test
    void typedSubscriptionPassesTheContext() {
        Bus bus = new Bus();
        Context ctx = Context.root().with(Context.Key.<String>of("k"), "v");
        List<Context> seen = new ArrayList<>();
        Events.subscribe(bus, PartyCreated.TYPE, PartyCreated.class, (c, e) -> seen.add(c));
        bus.publish(ctx, new PartyCreated(EventMeta.create(), "Acme"));
        assertSame(ctx, seen.get(0));
    }
}
