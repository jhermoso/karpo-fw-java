package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.traits.AuditStamp;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Description;
import io.github.jhermoso.karpo.fw.domain.vocab.DocumentKind;
import io.github.jhermoso.karpo.fw.domain.vocab.FactReference;
import io.github.jhermoso.karpo.fw.domain.vocab.Identification;
import io.github.jhermoso.karpo.fw.domain.vocab.LanguageCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.domain.vocab.Premises;
import io.github.jhermoso.karpo.fw.domain.vocab.RegionCode;
import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.TagSet;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import io.github.jhermoso.karpo.fw.testing.Golden;
import io.github.jhermoso.karpo.fw.testing.JsonTrees;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El dorado de T4b (regla 14): lo que escribe Go 1.27.0 con karpo-fw-go v0.5.0 para los tipos del
 * dominio con forma JSON. Escribir el valor Java da el árbol del dorado; leer el dorado da el valor,
 * o el que la tabla de la regla 14 dice cuando la forma pierde información.
 */
class DomainGoldenTest {

    private static final String FILE = Golden.text(DomainGoldenTest.class, "domain-go.json");
    private static final Instant AT = Instant.parse("2026-03-04T05:06:07Z");
    private static final Instant LATER = AT.plus(Duration.ofHours(36));
    private static final Instant NANOS = AT.plusNanos(123_456_789);
    private static final UUID PARTY = UUID.parse("0190a5f0-0000-7000-8000-0000000000f0");
    private static final Actor ANA = Actor.of(PARTY, "Ana García");
    private static final CountryCode ES = CountryCode.of("ES");
    private static final CountryCode FR = CountryCode.of("FR");

    @BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static <T> void same(String label, T value, Class<T> type) {
        lossy(label, value, value, type);
    }

    private static <T> void lossy(String label, T written, T read, Class<T> type) {
        String golden = JsonTrees.at(FILE, label);
        JsonTrees.assertSameTree(golden, Json.encode(written).text());
        assertEquals(read, Json.decode(RawJson.of(golden), type), label);
    }

    @Test
    void money() {
        same("money", Money.of("12.50", "EUR"), Money.class);
        same("moneyNegative", Money.of("-3.75", "USD"), Money.class);
        same("moneyZero", Money.of("0", "EUR"), Money.class);
        same("moneyLong", Money.of("0.000000000000000000001234", "JPY"), Money.class);
    }

    @Test
    void validPeriod() {
        same("periodOpen", ValidPeriod.openFrom(AT), ValidPeriod.class);
        same("periodClosed", ValidPeriod.of(AT, LATER), ValidPeriod.class);
        same("periodEmpty", ValidPeriod.of(AT, AT), ValidPeriod.class);
        same("periodNanos", ValidPeriod.of(AT, NANOS), ValidPeriod.class);
    }

    @Test
    void actorAndAuditStamp() {
        same("actor", ANA, Actor.class);
        same("actorSystem", Actor.SYSTEM, Actor.class);
        same("auditCreated", new AuditStamp(AT, ANA, Optional.empty(), Optional.empty()), AuditStamp.class);
        same("auditCreatedBySystem", new AuditStamp(AT, Actor.SYSTEM, Optional.empty(), Optional.empty()),
                AuditStamp.class);
        same("auditModified", new AuditStamp(AT, ANA, Optional.of(LATER), Optional.of(Actor.SYSTEM)), AuditStamp.class);
    }

    @Test
    void factIdentificationAndDocumentKind() {
        same("fact", FactReference.of(PARTY, "birth"), FactReference.class);
        same("identificationTaxId", Identification.of(DocumentKind.TAX_ID, ES, "12345678-z"), Identification.class);
        same("identificationPassport", Identification.of(DocumentKind.PASSPORT, FR, "12ab 34567"), Identification.class);
        same("identificationOwn", Identification.of(new DocumentKind("driving_licence"), ES, "x-99"),
                Identification.class);
        same("documentKind", DocumentKind.PASSPORT, DocumentKind.class);
        same("documentKindOwn", new DocumentKind("driving_licence"), DocumentKind.class);
    }

    @Test
    void regulationSource() {
        same("regulationMinimal", RegulationSource.of(Name.of("Ley"), List.of(), List.of(), false, Optional.empty()),
                RegulationSource.class);
        same("regulationRegions", RegulationSource.of(Name.of("Ley autonómica"), List.of(ES, FR),
                List.of(RegionCode.of("ES-MD")), false, Optional.empty()), RegulationSource.class);
        same("regulationInternal", RegulationSource.of(Name.of("Norma interna"), List.of(), List.of(), true,
                Optional.of(Description.of("Lo decidió el comité"))), RegulationSource.class);
        same("regulationDescription", RegulationSource.of(Name.of("RGPD"), List.of(ES), List.of(), false, Optional.empty())
                .withDescription(Description.of("Protección de datos")), RegulationSource.class);
    }

    private static FieldChange change(String field, Object oldValue, Object newValue) {
        return new FieldChange(field, Optional.ofNullable(oldValue), Optional.ofNullable(newValue));
    }

    /** Lo que no es cadena ni booleano vuelve sin su tipo, como el {@code any} de Go. */
    @Test
    void fieldChange() {
        same("changeAdded", change("name", null, "Ana"), FieldChange.class);
        same("changeRemoved", change("name", "Ana", null), FieldChange.class);
        same("changeChanged", change("name", "Ana", "Eva"), FieldChange.class);
        same("changeEmptyString", change("note", "", "x"), FieldChange.class);
        same("changeBool", change("active", false, true), FieldChange.class);
        same("changeFloat", change("ratio", 0.5, 1e21), FieldChange.class);
        lossy("changeZero", change("count", 0, 7L), change("count", 0.0, 7.0), FieldChange.class);
        lossy("changeDecimal", change("price", new BigDecimal("12.50"), new BigDecimal("13")),
                change("price", "12.5", "13"), FieldChange.class);
        lossy("changeMoney", change("total", Money.of("12.50", "EUR"), Money.of("13", "EUR")),
                change("total", Map.of("amount", "12.5", "currency", "EUR"), Map.of("amount", "13", "currency", "EUR")),
                FieldChange.class);
        lossy("changeUuid", change("owner", null, PARTY), change("owner", null, PARTY.toString()), FieldChange.class);
        lossy("changeTime", change("at", AT, NANOS),
                change("at", "2026-03-04T05:06:07Z", "2026-03-04T05:06:07.123456789Z"), FieldChange.class);
        lossy("changeList", change("tags", List.of(), List.of("a", 1, true)),
                change("tags", List.of(), List.of("a", 1.0, true)), FieldChange.class);
        lossy("changeMap", change("extra", null, Map.of("k", "v", "n", 2, "inner", List.of("x"))),
                change("extra", null, Map.of("k", "v", "n", 2.0, "inner", List.of("x"))), FieldChange.class);
    }

    @Test
    void fieldError() {
        same("fieldError", new FieldError("email", "format", "invalid email"), FieldError.class);
    }

    private static <T> void page(String label, Page<T> page, Class<T> item) {
        String golden = JsonTrees.at(FILE, label);
        JsonTrees.assertSameTree(golden, Json.encode(page).text());
        assertEquals(page, Json.decodePage(RawJson.of(golden), item), label);
    }

    @Test
    void pages() {
        page("pageStrings", Page.of(List.of("a", "b"), 5, 1, 2), String.class);
        page("pageMoney", Page.of(List.of(Money.of("1.10", "EUR"), Money.of("2", "EUR")), 2, 1, 20), Money.class);
        page("pageEmpty", Page.of(List.<String>of(), 0, 1, 20), String.class);
        page("pageNil", Page.of(List.<String>of(), 0, 1, 20), String.class);
    }

    record Tagged(TagSet tags, Optional<LanguageCode> language) {
    }

    /** Las formas accidentales de Go: el idioma y las etiquetas salen {@code {}} y no viajan. */
    @Test
    void languageAndTagSetWriteAnEmptyObject() {
        JsonTrees.assertSameTree(JsonTrees.at(FILE, "language"), Json.encode(LanguageCode.of("es")).text());
        same("tagSetEmpty", TagSet.EMPTY, TagSet.class);
        lossy("tagSet", TagSet.of("a", "b"), TagSet.EMPTY, TagSet.class);
        Tagged written = new Tagged(TagSet.of("a"), Optional.of(LanguageCode.of("es")));
        assertEquals("{\"language\":{},\"tags\":{}}", Json.encode(written).text());
        assertEquals(new Tagged(TagSet.EMPTY, Optional.empty()), Json.decode(Json.encode(written), Tagged.class));
    }

    @Test
    void premises() {
        same("premisesPartial", new Premises("5", "bis", "", "", "", "3.º", "izquierda"), Premises.class);
        same("premisesZero", new Premises("", "", "", "", "", "", ""), Premises.class);
    }
}
