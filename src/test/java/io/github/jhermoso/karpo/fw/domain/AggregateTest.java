package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Account;
import io.github.jhermoso.karpo.fw.domain.Fixtures.Deposited;
import io.github.jhermoso.karpo.fw.domain.Fixtures.Money;
import io.github.jhermoso.karpo.fw.domain.Fixtures.OrderId;
import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import io.github.jhermoso.karpo.fw.domain.Fixtures.SalesOrder;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class AggregateTest {

    @Test
    void eventsVersionAndMetadata() {
        Instant at = Instant.parse("2026-01-02T03:04:05Z");
        try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(at))) {
            PartyId id = new PartyId(UUID.generate());
            Account acc = new Account(id);
            assertTrue(acc.isNew());
            assertEquals(0, acc.version());
            assertEquals("test.account", acc.aggregateType());

            Money m = new Money(100, "EUR");
            acc.deposit(m);
            assertThrows(RuleViolationException.class, () -> acc.deposit(new Money(1, "USD")));
            assertEquals(100, acc.balance());

            List<Event> events = acc.pendingEvents();
            assertEquals(1, events.size());
            EventMeta meta = events.get(0).meta();
            assertEquals(Optional.of(id.toString()), meta.aggregateId());
            assertEquals(Optional.of("test.account"), meta.aggregateType());
            assertEquals(OptionalLong.of(1), meta.aggregateVersion());
            assertEquals(at, meta.occurredAt());
            assertFalse(meta.eventId().isEmpty());
            assertEquals("test.deposited", events.get(0).eventType());
            assertEquals(100, assertInstanceOf(Deposited.class, events.get(0)).amount());

            AggregateRoot.markPersisted(acc, 1);
            acc.clearEvents();
            assertEquals(1, acc.version());
            assertFalse(acc.isNew());
            assertTrue(acc.pendingEvents().isEmpty());

            acc.deposit(m);
            assertEquals(OptionalLong.of(2), acc.pendingEvents().get(0).meta().aggregateVersion(),
                "event version must be the version after the next save");
        }
    }

    @Test
    void typeSafety() {
        // Garantía de compilación: Account es un AggregateRoot<PartyId> y SalesOrder un
        // AggregateRoot<OrderId>; un repositorio de uno no puede recibir el otro.
        AggregateRoot<PartyId> account = new Account(new PartyId(UUID.generate()));
        AggregateRoot<OrderId> order = new SalesOrder(new OrderId(UUID.generate()));
        assertInstanceOf(AggregateRoot.class, account);
        assertInstanceOf(BaseAggregateRoot.class, order);
        assertEquals("test.order", order.aggregateType());
    }

    @Test
    void emptyKindIsRejectedBeforeTheIdentity() {
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class,
            () -> new Account("", new PartyId(UUID.NIL)));
        assertEquals("invalid identity: aggregate kind must not be empty", e.getMessage());
        assertThrows(NullPointerException.class, () -> new Account(null, new PartyId(UUID.generate())));
        assertThrows(InvalidIdentityException.class, () -> new Account("test.account", null));
    }

    @Test
    void raiseRejectsNull() {
        Account acc = new Account(new PartyId(UUID.generate()));
        assertThrows(NullPointerException.class, acc::raiseNothing);
        assertTrue(acc.pendingEvents().isEmpty());
    }

    @Test
    void pendingEventsIsAnImmutableCopy() {
        Account acc = new Account(new PartyId(UUID.generate()));
        acc.deposit(new Money(1, "EUR"));
        List<Event> snapshot = acc.pendingEvents();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(snapshot.get(0)));
        acc.deposit(new Money(2, "EUR"));
        assertEquals(1, snapshot.size(), "a snapshot does not follow later events");
        assertEquals(2, acc.pendingEvents().size());
        assertNotEquals(acc.pendingEvents().get(0).meta().eventId(), acc.pendingEvents().get(1).meta().eventId());
    }

    @Test
    void eventMetaCreateHasNoAggregate() {
        Instant at = Instant.parse("2026-03-04T05:06:07Z");
        try (DomainClock.Restore _ = DomainClock.set(Fixtures.fixedClock(at))) {
            EventMeta meta = EventMeta.create();
            assertEquals(at, meta.occurredAt());
            assertEquals(36, meta.eventId().length());
            assertEquals(Optional.empty(), meta.aggregateType());
            assertEquals(Optional.empty(), meta.aggregateId());
            assertEquals(OptionalLong.empty(), meta.aggregateVersion());
            assertNotEquals(meta.eventId(), EventMeta.create().eventId());

            EventMeta own = EventMeta.forAggregate("t", "id-1", 7);
            assertEquals(at, own.occurredAt());
            assertEquals(Optional.of("t"), own.aggregateType());
            assertEquals(Optional.of("id-1"), own.aggregateId());
            assertEquals(OptionalLong.of(7), own.aggregateVersion());
            assertEquals(36, own.eventId().length());
        }
    }

    @Test
    void eventMetaRejectsNullComponents() {
        Instant at = Instant.EPOCH;
        Optional<String> none = Optional.empty();
        OptionalLong noVersion = OptionalLong.empty();
        assertThrows(NullPointerException.class, () -> new EventMeta(null, at, none, none, noVersion));
        assertThrows(NullPointerException.class, () -> new EventMeta("e", null, none, none, noVersion));
        assertThrows(NullPointerException.class, () -> new EventMeta("e", at, null, none, noVersion));
        assertThrows(NullPointerException.class, () -> new EventMeta("e", at, none, null, noVersion));
        assertThrows(NullPointerException.class, () -> new EventMeta("e", at, none, none, null));
    }
}
