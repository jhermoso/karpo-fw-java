package io.github.jhermoso.karpo.fw.domain;

import java.time.Instant;
import java.time.InstantSource;

/** Los tipos de prueba de domain_test.go. */
final class Fixtures {

    private Fixtures() {
    }

    static final class PartyId extends UuidIdentifier {
        PartyId(UUID value) {
            super(value);
        }
    }

    static final class OrderId extends UuidIdentifier {
        OrderId(UUID value) {
            super(value);
        }
    }

    static final class InvoiceNo extends LongIdentifier {
        InvoiceNo(long value) {
            super(value);
        }
    }

    static final class LineNo extends LongIdentifier {
        LineNo(long value) {
            super(value);
        }
    }

    /** El Money de la prueba de Go: un valor validado con Validation. */
    record Money(long amount, String currency) {

        Money {
            Validation v = new Validation();
            v.require(amount >= 0, "amount", "range", "amount must not be negative");
            v.require(currency.length() == 3, "currency", "format", "currency must be ISO 4217");
            v.throwIfInvalid();
        }
    }

    record Deposited(EventMeta meta, long amount) implements Event {

        @Override
        public String eventType() {
            return "test.deposited";
        }
    }

    static final class Account extends BaseAggregateRoot<PartyId> {

        private long balance;
        private String currency = "";

        Account(PartyId id) {
            super("test.account", id);
        }

        Account(String kind, PartyId id) {
            super(kind, id);
        }

        void deposit(Money m) {
            if (!currency.isEmpty() && !currency.equals(m.currency())) {
                throw new RuleViolationException("account.currency", "currency mismatch");
            }
            balance += m.amount();
            currency = m.currency();
            raise(new Deposited(newEventMeta(), m.amount()));
        }

        void raiseNothing() {
            raise(null);
        }

        long balance() {
            return balance;
        }
    }

    static final class SalesOrder extends BaseAggregateRoot<OrderId> {

        SalesOrder(OrderId id) {
            super("test.order", id);
        }
    }

    /** Una entidad que no es agregado, con el mismo tipo de identidad que Account. */
    static final class Contact extends BaseEntity<PartyId> {

        Contact(PartyId id) {
            super(id);
        }
    }

    static InstantSource fixedClock(Instant at) {
        return () -> at;
    }
}
