package io.github.jhermoso.karpo.fw.application.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.application.Envelope;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class MessagingTest {

    @ParameterizedTest
    @CsvSource({
        "parties.party-registered.v1, true", "a.b.c.v12, true",
        "parties.party-registered, false", "PartyRegistered, false", "parties.v1, false",
        "parties.party_registered.v1, false", "parties.party-registered.v0, false",
    })
    void validType(String type, boolean want) {
        assertEquals(want, Messaging.validType(type));
    }

    @Test
    void lagIsMeasuredWithTheDomainClock() {
        try (var _ = DomainClock.set(new FakeClock(Fixtures.AT.plusSeconds(90)))) {
            Envelope env = new Envelope(Optional.of("m"), Fixtures.AccountOpenedV1.TYPE, "accounts", Optional.empty(),
                    Fixtures.AT, Optional.empty(), Optional.empty(), RawJson.of("{}"));
            assertEquals(Duration.ofSeconds(90), Messaging.lag(env));
        }
    }
}
