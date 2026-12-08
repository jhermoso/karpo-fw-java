package io.github.jhermoso.karpo.fw.application.authz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.json.Json;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** La forma JSON del contexto de autorización y de sus enumerados, leída de vuelta. */
class AuthzJsonTest {

    private static <T> T roundTrip(T value, Class<T> type) {
        return Json.decode(RawJson.of(Json.encode(value).text()), type);
    }

    @Test
    void contextRoundTripsWithAndWithoutOptionals() {
        UUID org = UUID.generate();
        List<Grant> grants = List.of(new Grant(org, AccessLevel.FULL, true));
        AuthorizationContext full = AuthorizationContext.builder("t", UUID.generate(), "Ana", ActorKind.HUMAN)
                .actorPartyId(UUID.generate()).grants(grants).correlationId("corr-1").build();
        AuthorizationContext back = roundTrip(full, AuthorizationContext.class);
        assertEquals(full, back);
        assertEquals(full.actorPartyId(), back.actorPartyId());
        assertEquals(Optional.of("corr-1"), back.correlationId());
        AuthorizationContext service = AuthorizationContext.builder("t", UUID.generate(), "relay", ActorKind.SERVICE)
                .build();
        assertEquals(service, roundTrip(service, AuthorizationContext.class));
    }

    @Test
    void enumsParseTheirTextAndRejectTheRest() {
        for (ActorKind k : ActorKind.values()) {
            assertEquals(k, ActorKind.parse(k.text()));
        }
        for (Outcome o : Outcome.values()) {
            assertEquals(o, Outcome.parse(o.text()));
        }
        assertThrows(IllegalArgumentException.class, () -> ActorKind.parse("robot"));
        assertThrows(IllegalArgumentException.class, () -> Outcome.parse("maybe"));
    }
}
