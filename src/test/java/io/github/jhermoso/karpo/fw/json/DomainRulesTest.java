package io.github.jhermoso.karpo.fw.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.domain.traits.AuditStamp;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.domain.vocab.DocumentKind;
import io.github.jhermoso.karpo.fw.domain.vocab.FactReference;
import io.github.jhermoso.karpo.fw.domain.vocab.Identification;
import io.github.jhermoso.karpo.fw.domain.vocab.LanguageCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.Premises;
import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.TagSet;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Regla 14, lo que no cubre el dorado: lecturas tolerantes y rechazos, tipo a tipo. */
class DomainRulesTest {

    private static final String PARTY = "0190a5f0-0000-7000-8000-0000000000f0";

    @BeforeEach
    void forgetVerdicts() {
        Shapes.forget();
    }

    private static <T> T read(String json, Class<T> type) {
        return Json.decode(RawJson.of(json), type);
    }

    private static JsonCodecException rejects(String json, Class<?> type) {
        return assertThrows(JsonCodecException.class, () -> read(json, type), json);
    }

    /** El tipo rechazó el contenido: la causa es su excepción de validación y nombra el campo. */
    private static void rejectsField(String json, Class<?> type, String field) {
        JsonCodecException e = rejects(json, type);
        ValidationException cause = assertInstanceOf(ValidationException.class, e.getCause(), e.getMessage());
        assertTrue(cause.getMessage().contains(field), cause.getMessage());
        assertTrue(e.getMessage().startsWith(type.getName() + " rejected its content: "), e.getMessage());
    }

    @Test
    void moneyRejections() {
        rejectsField("{\"amount\":\"1\"}", Money.class, "currency");
        rejectsField("{\"amount\":\"1\",\"currency\":null}", Money.class, "currency");
        rejectsField("{\"amount\":\"1\",\"currency\":\"\"}", Money.class, "currency");
        assertTrue(rejects("{\"amount\":\"1\",\"currency\":\"XXQ\"}", Money.class).getMessage()
                .startsWith("property \"currency\": "));
        assertTrue(rejects("{\"amount\":\"1e3\",\"currency\":\"EUR\"}", Money.class).getMessage()
                .startsWith("property \"amount\": "));
        assertEquals("property \"amount\": required property is missing",
                rejects("{\"currency\":\"EUR\"}", Money.class).getMessage());
        assertEquals("expected an object but found a string", rejects("\"12 EUR\"", Money.class).getMessage());
    }

    @Test
    void moneyAmountMayBeANumber() {
        assertEquals(Money.of("12.5", "EUR"), read("{\"amount\":12.50,\"currency\":\"EUR\"}", Money.class));
    }

    @Test
    void validPeriodRejections() {
        rejectsField("{}", ValidPeriod.class, "from");
        rejectsField("{\"from\":null}", ValidPeriod.class, "from");
        rejectsField("{\"from\":\"2026-03-04T05:06:07Z\",\"to\":\"2026-03-04T05:06:06Z\"}", ValidPeriod.class, "to");
        assertEquals(Optional.empty(), read("{\"from\":\"2026-03-04T05:06:07Z\",\"to\":null}", ValidPeriod.class).to());
    }

    @Test
    void actorReadsTheSystemActorAndTrimsNames() {
        assertSame(Actor.SYSTEM, read("{\"name\":\"System\"}", Actor.class));
        assertSame(Actor.SYSTEM, read("{\"partyId\":null,\"name\":\"System\"}", Actor.class));
        assertSame(Actor.SYSTEM,
                read("{\"partyId\":\"00000000-0000-0000-0000-000000000000\",\"name\":\"System\"}", Actor.class));
        Actor ana = read("{\"partyId\":\"" + PARTY + "\",\"name\":\"  Ana \"}", Actor.class);
        assertEquals(Actor.of(UUID.parse(PARTY), "Ana"), ana);
        assertEquals("Ana", ana.name());
    }

    @Test
    void actorRejections() {
        assertEquals("an actor without partyId must be the system actor, but its name is \"Ana\"",
                rejects("{\"name\":\"Ana\"}", Actor.class).getMessage());
        rejects("{\"partyId\":\"00000000-0000-0000-0000-000000000000\",\"name\":\"Ana\"}", Actor.class);
        rejectsField("{\"partyId\":\"" + PARTY + "\",\"name\":\"  \"}", Actor.class, "name");
        assertEquals("property \"partyId\": an empty string is not an identifier",
                rejects("{\"partyId\":\"\",\"name\":\"System\"}", Actor.class).getMessage());
        assertTrue(rejects("{\"partyId\":\"zz\",\"name\":\"Ana\"}", Actor.class).getMessage()
                .startsWith("property \"partyId\": "));
        assertEquals("property \"name\": required property is missing",
                rejects("{\"partyId\":\"" + PARTY + "\"}", Actor.class).getMessage());
        assertEquals("property \"name\": expected a string but found a number",
                rejects("{\"name\":7}", Actor.class).getMessage());
        assertEquals("expected an object but found a string", rejects("\"System\"", Actor.class).getMessage());
    }

    @Test
    void factReferenceAndIdentificationRejections() {
        rejectsField("{\"factId\":\"00000000-0000-0000-0000-000000000000\",\"factTypeCode\":\"A\"}",
                FactReference.class, "factId");
        rejectsField("{\"factId\":\"" + PARTY + "\",\"factTypeCode\":\"\"}", FactReference.class, "factTypeCode");
        rejectsField("{\"factId\":\"" + PARTY + "\",\"factTypeCode\":\"" + "A".repeat(51) + "\"}", FactReference.class,
                "factTypeCode");
        // La clave es la de Go, no el nombre del componente.
        assertEquals("property \"factTypeCode\": required property is missing",
                rejects("{\"factId\":\"" + PARTY + "\",\"typeCode\":\"A\"}", FactReference.class).getMessage());
        rejectsField("{\"kind\":\"tax_id\",\"country\":\"ES\",\"number\":\"12345678A\"}", Identification.class, "number");
        assertEquals("property \"country\": required property is missing",
                rejects("{\"kind\":\"tax_id\",\"number\":\"12345678Z\"}", Identification.class).getMessage());
    }

    @Test
    void regulationSourceRejections() {
        rejectsField("{\"name\":\"Norma\",\"internalPolicy\":true}", RegulationSource.class, "justification");
        rejectsField("{\"name\":\"Ley\",\"countries\":[\"ES\"],\"regions\":[\"FR-75\"]}", RegulationSource.class,
                "regions");
        RegulationSource nulls = read("{\"name\":\"Ley\",\"description\":null,\"countries\":null,\"regions\":null,"
                + "\"internalPolicy\":null,\"justification\":null}", RegulationSource.class);
        assertEquals(read("{\"name\":\"Ley\"}", RegulationSource.class), nulls);
    }

    @Test
    void auditStampAndFieldErrorRejections() {
        assertEquals("property \"createdBy\": required property is missing",
                rejects("{\"createdAt\":\"2026-03-04T05:06:07Z\"}", AuditStamp.class).getMessage());
        assertEquals("property \"message\": required property is missing",
                rejects("{\"field\":\"a\",\"code\":\"b\"}", FieldError.class).getMessage());
        assertEquals("property \"code\": expected a string but found null",
                rejects("{\"field\":\"a\",\"code\":null,\"message\":\"c\"}", FieldError.class).getMessage());
    }

    @Test
    void fieldChangeValues() {
        FieldChange change = read("{\"field\":\"a\",\"old\":\"\",\"new\":null}", FieldChange.class);
        assertEquals(new FieldChange("a", Optional.of(""), Optional.empty()), change);
        assertEquals("{\"field\":\"a\",\"old\":\"\"}", Json.encode(change).text());
        FieldChange nested = read("{\"field\":\"a\",\"new\":[null,{\"k\":null}]}", FieldChange.class);
        List<?> list = (List<?>) nested.newValue().orElseThrow();
        assertEquals(Arrays.asList(null, java.util.Collections.singletonMap("k", null)), list);
        assertThrows(UnsupportedOperationException.class, () -> list.remove(0));
        assertThrows(UnsupportedOperationException.class, () -> ((Map<?, ?>) list.get(1)).clear());
        JsonCodecException e = assertThrows(JsonCodecException.class,
                () -> Json.encode(new FieldChange("a", Optional.empty(), Optional.of(Duration.ofSeconds(1)))));
        assertEquals("type java.time.Duration has no JSON form", e.getMessage());
        assertThrows(JsonCodecException.class,
                () -> Json.encode(new FieldChange("a", Optional.of(Duration.ofSeconds(1)), Optional.empty())));
        assertEquals("property \"field\": required property is missing",
                rejects("{\"old\":1}", FieldChange.class).getMessage());
        assertEquals("property \"field\": expected a string but found a number",
                rejects("{\"field\":1}", FieldChange.class).getMessage());
        assertEquals("expected an object but found an array", rejects("[]", FieldChange.class).getMessage());
    }

    record Listing(Page<Money> prices) {
    }

    record Untyped(Object anything) {
    }

    @Test
    void pages() {
        Page<String> empty = Json.decodePage(
                RawJson.of("{\"items\":null,\"total\":0,\"number\":1,\"size\":20,\"totalPages\":0}"), String.class);
        assertEquals(new Page<>(List.of(), 0, 1, 20, 0), empty);
        // No recalcula totalPages: lo que viene es lo que queda.
        Page<String> odd = Json.decodePage(
                RawJson.of("{\"items\":[\"a\"],\"total\":9,\"number\":2,\"size\":3,\"totalPages\":7}"), String.class);
        assertEquals(new Page<>(List.of("a"), 9, 2, 3, 7), odd);
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.decodePage(
                RawJson.of("{\"items\":[{\"amount\":\"1\"}],\"total\":1,\"number\":1,\"size\":20,\"totalPages\":1}"),
                Money.class));
        assertTrue(e.getMessage().startsWith("property \"items\": "), e.getMessage());
        assertThrows(JsonCodecException.class, () -> Json.decodePage(RawJson.of("{\"items\":[]}"), String.class));
        assertThrows(JsonCodecException.class, () -> Json.decodePage(RawJson.of("{}"), Duration.class));

        assertThrows(JsonCodecException.class, () -> Json.requireShape(Page.class));
        Json.requireShape(Listing.class);
        Listing listing = new Listing(Page.of(List.of(Money.of("1", "EUR")), 1, 1, 20));
        assertEquals(listing, Json.decode(Json.encode(listing), Listing.class));
        JsonCodecException inner = assertThrows(JsonCodecException.class,
                () -> Json.encode(Page.of(List.of(Duration.ZERO), 1, 1, 20)));
        assertEquals("type java.time.Duration has no JSON form", inner.getMessage());
    }

    record Spoken(LanguageCode language) {
    }

    record MaybeSpoken(Optional<LanguageCode> language) {
    }

    @Test
    void languageCodeCannotBeReadBack() {
        assertEquals("{}", Json.encode(LanguageCode.of("es")).text());
        assertEquals(new MaybeSpoken(Optional.empty()), read("{\"language\":{}}", MaybeSpoken.class));
        assertEquals("property \"language\": a LanguageCode cannot be read back: its JSON form carries no code",
                rejects("{\"language\":{}}", Spoken.class).getMessage());
        assertEquals("expected an object but found a string", rejects("\"es\"", LanguageCode.class).getMessage());
        assertEquals("property \"language\": expected an object but found a string",
                rejects("{\"language\":\"es\"}", MaybeSpoken.class).getMessage());
    }

    @Test
    void tagSetReadsEmpty() {
        assertEquals("{}", Json.encode(TagSet.of("a", "b")).text());
        assertSame(TagSet.EMPTY, read("{}", TagSet.class));
        assertEquals("expected an object but found an array", rejects("[\"a\"]", TagSet.class).getMessage());
    }

    @Test
    void premisesKeysAreCapitalised() {
        Premises expected = new Premises("5", "", "", "", "", "", "");
        assertEquals(expected, read("{\"Number\":\"5\",\"Door\":null,\"door\":\"B\",\"floor\":\"3\"}", Premises.class));
        assertEquals(new Premises(" 5 ", "", "", "", "", "", ""), read("{\"Number\":\" 5 \"}", Premises.class));
        assertEquals("property \"Block\": expected a string but found a number",
                rejects("{\"Block\":2}", Premises.class).getMessage());
    }

    @Test
    void documentKindIsAnOpenSet() {
        assertEquals(new DocumentKind("whatever I like"), read("\"whatever I like\"", DocumentKind.class));
    }

    @Test
    void everyDomainTypeOfRuleFourteenHasAShape() {
        for (Class<?> type : List.of(Money.class, ValidPeriod.class, Actor.class, FactReference.class,
                Identification.class, RegulationSource.class, AuditStamp.class, FieldChange.class, FieldError.class,
                DocumentKind.class, LanguageCode.class, TagSet.class, Premises.class)) {
            Json.requireShape(type);
        }
        JsonCodecException e = assertThrows(JsonCodecException.class, () -> Json.requireShape(Untyped.class));
        assertEquals("type java.lang.Object has no JSON form (at Untyped.anything)", e.getMessage());
    }

    /**
     * {@code register} corre una vez, al iniciar la tabla; aquí se repite con una tabla nueva para
     * que la mutación vea sus campos tolerantes y omitibles.
     */
    @Test
    void registerBuildsEveryDomainShapeAgain() {
        Map<Class<?>, Rule> fresh = new java.util.HashMap<>();
        Domain.register(fresh);
        for (Class<?> c : List.of(Money.class, ValidPeriod.class, RegulationSource.class, FactReference.class)) {
            assertTrue(fresh.get(c) != null, c.getName());
        }
    }
}
