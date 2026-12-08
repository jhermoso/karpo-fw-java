package io.github.jhermoso.karpo.fw.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.authz.AccessLevel;
import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.application.authz.Grant;
import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.application.authz.Resolution;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.json.JsonCodecException;
import io.github.jhermoso.karpo.fw.testing.Golden;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Los dorados de T7: lo que escribe Go 1.27.0 con karpo-fw-go v0.5.0 para los tipos de aplicación con forma JSON. */
class ApplicationGoldenTest {

    private static final String FILE = Golden.text(ApplicationGoldenTest.class, "application-go.json");
    private static final Instant AT = Instant.parse("2026-03-04T05:06:07Z");

    private static UUID u(String n) {
        return UUID.parse("0190a5f0-0000-7000-8000-0000000000" + n);
    }

    private static <T> void same(String label, T value, Class<T> type) {
        String golden = JsonTrees.at(FILE, label);
        JsonTrees.assertSameTree(golden, Json.encode(value).text());
        assertEquals(value, Json.decode(RawJson.of(golden), type), label);
    }

    private static <T> T read(String json, Class<T> type) {
        return Json.decode(RawJson.of(json), type);
    }

    private static final List<Grant> GRANTS =
            List.of(new Grant(u("a1"), AccessLevel.FULL, true), new Grant(u("a2"), AccessLevel.READ_ONLY, false));
    private static final List<Permission> PERMISSIONS =
            List.of(new Permission("sales.order.read"), new Permission("sales.order.write"));

    private static AuthorizationContext full() {
        return AuthorizationContext.builder("erp-security", u("01"), "Ana", ActorKind.HUMAN).actorPartyId(u("f0"))
                .grants(GRANTS).permissions(PERMISSIONS).requestedOrganizations(List.of(u("a2")))
                .policyVersion(Authz.policyVersion(true, List.of("clerk"), PERMISSIONS, GRANTS)).correlationId("corr-1")
                .build();
    }

    private static AuthorizationContext minimal() {
        return AuthorizationContext.builder("", u("02"), "relay", ActorKind.SERVICE).build();
    }

    @Test
    void envelopes() {
        // La carga se reescribe compacta al leer, en el orden en que viene.
        same("envelope", new Envelope(Optional.of("m-1"), "sales.order-placed.v1", "sales", Optional.of("o-1"), AT,
                Optional.of("corr-1"), Optional.of("evt-1"), RawJson.of("{\"total\":\"12.5\",\"lines\":[1,2]}")), Envelope.class);
        // Sin id ni sujeto, en el cable van como cadena vacía, y la cadena vacía se lee como ausente.
        Envelope minimal = new Envelope(Optional.empty(), "sales.order-placed.v1", "sales", Optional.empty(), AT,
                Optional.empty(), Optional.empty(), RawJson.of("{}"));
        same("envelopeMinimal", minimal, Envelope.class);
        assertTrue(Json.encode(minimal).text().contains("\"id\":\"\""));
        assertTrue(Json.encode(minimal).text().contains("\"subject\":\"\""));
        for (String missing : List.of("type", "source", "time", "data")) {
            String doc = JsonTrees.at(FILE, "envelope").replace("\"" + missing + "\"", "\"x\"");
            assertEquals("property \"" + missing + "\": required property is missing",
                    assertThrows(JsonCodecException.class, () -> read(doc, Envelope.class)).getMessage());
        }
    }

    @Test
    void importProvenance() {
        same("importProvenance", new ImportProvenance("legacy-erp", u("b1"), Optional.of("parties.csv")),
                ImportProvenance.class);
        same("importProvenanceMinimal", new ImportProvenance("legacy-erp", u("b1"), Optional.empty()), ImportProvenance.class);
    }

    @Test
    void authorizationContextAndResolution() {
        same("context", full(), AuthorizationContext.class);
        same("contextMinimal", minimal(), AuthorizationContext.class);
        same("resolutionAllowed", Resolution.allowed(minimal()), Resolution.class);
        same("resolutionDenied", Resolution.denied(Resolution.REASON_LOCKED_USER), Resolution.class);
        same("resolutionUndetermined", Resolution.undetermined("repository-failure"), Resolution.class);
        assertEquals(List.of(u("a2")), full().effectiveOrganizationIds());
    }

    /** Un contexto leído se revalida, y las listas nulas se leen vacías. */
    @Test
    void authorizationContextIsRevalidatedWhenRead() {
        String minimal = JsonTrees.at(FILE, "contextMinimal");
        String nulls = Json.encode(minimal()).text().replace("\"grants\":[]", "\"grants\":null")
                .replace("\"permissions\":[]", "\"permissions\":null");
        assertTrue(nulls.contains("\"grants\":null") && nulls.contains("\"permissions\":null"), nulls);
        assertEquals(minimal(), read(nulls, AuthorizationContext.class));
        JsonCodecException human = assertThrows(JsonCodecException.class,
                () -> read(minimal.replace("\"service\"", "\"human\""), AuthorizationContext.class));
        assertInstanceOf(ValidationException.class, human.getCause());
        assertTrue(human.getMessage().contains("a human actor requires a party id"), human.getMessage());
        JsonCodecException outside = assertThrows(JsonCodecException.class,
                () -> read(Json.encode(full()).text().replace("\"effectiveOrganizationIds\":[\"0190a5f0-0000-7000-8000-0000000000a2\"",
                        "\"effectiveOrganizationIds\":[\"0190a5f0-0000-7000-8000-0000000000a9\""), AuthorizationContext.class));
        assertInstanceOf(ValidationException.class, outside.getCause());
        assertThrows(JsonCodecException.class,
                () -> read(minimal.replace("\"service\"", "\"robot\""), AuthorizationContext.class));
        // Un nivel de acceso desconocido es Restricted, como en Go.
        assertEquals(new Grant(u("a1"), AccessLevel.RESTRICTED, false),
                read("{\"organizationId\":\"" + u("a1") + "\",\"level\":\"bogus\",\"includeSubsidiaries\":false}", Grant.class));
        assertThrows(JsonCodecException.class,
                () -> read("{\"outcome\":\"allow\"}", Resolution.class));
        assertThrows(JsonCodecException.class, () -> read("{\"outcome\":\"maybe\"}", Resolution.class));
    }

    @Test
    void migrationStatus() {
        same("migrationApplied", new MigrationStatus("sales", 3, "add_orders", MigrationState.APPLIED, Optional.of(AT)),
                MigrationStatus.class);
        same("migrationPending", new MigrationStatus("sales", 4, "add_lines", MigrationState.PENDING, Optional.empty()),
                MigrationStatus.class);
        assertEquals(List.of("pending", "applied", "dirty", "modified", "unknown"),
                List.of(MigrationState.values()).stream().map(MigrationState::text).toList());
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> read(
                JsonTrees.at(FILE, "migrationPending").replace("\"pending\"", "\"exploded\""), MigrationStatus.class));
        assertTrue(e.getMessage().contains("unknown migration state: exploded"), e.getMessage());
    }

    @Test
    void auditRecords() {
        Actor ana = Actor.of(u("f0"), "Ana García");
        same("auditFull", new AuditRecord("a-1", "sales.order", "o-1", 2, AuditOperation.UPDATED, ana, Optional.of(Channel.WEB),
                Optional.of(new ImportProvenance("legacy-erp", u("b1"), Optional.empty())), Optional.of("corr-1"), AT,
                List.of(new FieldChange("name", Optional.of("Ana"), Optional.of("Eva")),
                        new FieldChange("note", Optional.empty(), Optional.of(""))),
                List.of("sales.order-placed.v1")), AuditRecord.class);
        same("auditMinimal", new AuditRecord("a-2", "sales.order", "o-2", 0, AuditOperation.CREATED, Actor.SYSTEM,
                Optional.empty(), Optional.empty(), Optional.empty(), AT, List.of(), List.of()), AuditRecord.class);
        String minimal = JsonTrees.at(FILE, "auditMinimal");
        assertTrue(assertThrows(JsonCodecException.class,
                () -> read(minimal.replace("\"created\"", "\"exploded\""), AuditRecord.class)).getMessage()
                .contains("unknown audit operation: exploded"));
        assertTrue(assertThrows(JsonCodecException.class,
                () -> read(minimal.replace("\"at\":", "\"channel\": \"fax\", \"at\":"), AuditRecord.class)).getMessage()
                .contains("unknown channel: fax"));
        assertEquals("property \"actor\": required property is missing", assertThrows(JsonCodecException.class,
                () -> read(minimal.replace("\"actor\"", "\"x\""), AuditRecord.class)).getMessage());
        assertEquals(List.of("created", "updated", "deleted"),
                List.of(AuditOperation.values()).stream().map(AuditOperation::text).toList());
        AuditRecord full = read(JsonTrees.at(FILE, "auditFull"), AuditRecord.class);
        assertThrows(UnsupportedOperationException.class, () -> full.events().add("x"));
        assertThrows(UnsupportedOperationException.class, () -> full.changes().clear());
    }
}
