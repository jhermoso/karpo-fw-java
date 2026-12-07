package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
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
}
