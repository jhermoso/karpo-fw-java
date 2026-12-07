package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Las comprobaciones JSON de las pruebas de Go del dominio (docs/correspondencias.md, §4.1), que
 * viven aquí porque el dominio no depende del códec.
 */
class DomainJsonTest {

    @org.junit.jupiter.api.BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    record IdHolder(PartyId id) {
    }

    /** {@code TestTypedIdentifiers} (domain_test.go:95-101): ida y vuelta de un identificador con tipo. */
    @Test
    void typedIdentifierRoundTrip() {
        PartyId id = new PartyId(UUID.generate());
        RawJson json = Json.encode(new IdHolder(id));
        assertEquals("{\"id\":\"" + id.baseUuid() + "\"}", json.text());
        assertEquals(new IdHolder(id), Json.decode(json, IdHolder.class));
    }

    record DateHolder(Date d) {
    }

    /** {@code TestDate} (vocab_test.go:208-210): la fecha es su texto ISO. */
    @Test
    void dateJson() {
        RawJson json = Json.encode(new DateHolder(Date.of(2025, 12, 24)));
        assertEquals("{\"d\":\"2025-12-24\"}", json.text());
        assertEquals(new DateHolder(Date.of(2025, 12, 24)), Json.decode(json, DateHolder.class));
    }

    /** {@code TestMoney} (vocab_test.go:143-150): el importe sale como cadena sin ceros finales. */
    @Test
    void moneyJson() {
        RawJson json = Json.encode(Money.of("12.50", "EUR"));
        assertEquals("{\"amount\":\"12.5\",\"currency\":\"EUR\"}", json.text());
        assertEquals(Money.of("12.5", "EUR"), Json.decode(json, Money.class));
    }

    /** {@code TestValidPeriod} (vocab_test.go:257-261): el periodo vacío [t, t) va y vuelve. */
    @Test
    void emptyValidPeriodRoundTrip() {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        ValidPeriod empty = ValidPeriod.of(t, t);
        assertTrue(empty.isEmpty());
        assertEquals(empty, Json.decode(Json.encode(empty), ValidPeriod.class));
    }

    /** {@code TestValidPeriod} (vocab_test.go:272-276): ida y vuelta de un periodo cerrado. */
    @Test
    void validPeriodRoundTrip() {
        ValidPeriod period = ValidPeriod.of(Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"));
        RawJson json = Json.encode(period);
        assertEquals("{\"from\":\"2026-01-01T00:00:00Z\",\"to\":\"2026-02-01T00:00:00Z\"}", json.text());
        assertEquals(period, Json.decode(json, ValidPeriod.class));
    }
}
