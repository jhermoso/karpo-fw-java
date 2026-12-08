package io.github.jhermoso.karpo.fw.application.messaging;

import io.github.jhermoso.karpo.fw.application.IntegrationEvent;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

/** Los eventos de las pruebas de mensajería. */
final class Fixtures {

    static final Instant AT = Instant.parse("2026-09-27T10:00:00Z");

    private Fixtures() {
    }

    record AccountOpened(EventMeta meta, String owner, long limit) implements Event {
        static final String TYPE = "accounts.account_opened";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    record AccountNoted(EventMeta meta) implements Event {
        static final String TYPE = "accounts.account_noted";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    record AccountOpenedV1(String accountId, String owner) implements IntegrationEvent {
        static final String TYPE = "accounts.account-opened.v1";

        @Override
        public String integrationEventType() {
            return TYPE;
        }
    }

    record BadType() implements IntegrationEvent {
        @Override
        public String integrationEventType() {
            return "AccountOpened";
        }
    }

    static AccountOpened opened(String owner) {
        return new AccountOpened(new EventMeta(UUID.generate().toString(), AT, Optional.of("account"),
                Optional.of("acc-1"), OptionalLong.of(1)), owner, 0);
    }

    static AccountNoted noted() {
        return new AccountNoted(EventMeta.create());
    }
}
