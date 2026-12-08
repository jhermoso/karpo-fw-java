package io.github.jhermoso.karpo.fw.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.InvalidIdentityException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IdsTest {

    private static String uuidN(int i) {
        return String.format("00000000-0000-4000-8000-%012d", i + 1);
    }

    private static List<String> many(int n) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(uuidN(i));
        }
        return out;
    }

    private static List<String> codes(Validation v) {
        return v.error().map(e -> e.errors().stream().map(f -> f.field() + "/" + f.code()).toList()).orElse(List.of());
    }

    /** {@code TestParseIDs_SplitsTrimsAndSkipsEmpty}. */
    @Test
    void splitsTrimsAndSkipsEmpty() {
        Validation v = new Validation();
        List<UUID> got = Ids.parse(v, List.of(" " + uuidN(1) + " ,, " + uuidN(2), "", uuidN(3)), UUID::parse).orElseThrow();
        assertFalse(v.hasErrors());
        assertEquals(List.of(UUID.parse(uuidN(1)), UUID.parse(uuidN(2)), UUID.parse(uuidN(3))), got);
        assertThrows(UnsupportedOperationException.class, () -> got.add(UUID.generate()));
        // El recorte es el de Go: el espacio duro (U+00A0) también se quita.
        assertEquals(1, Ids.parse(v, List.of("\u00a0" + uuidN(1) + "\u00a0"), UUID::parse).orElseThrow().size());
    }

    /** {@code TestParseIDs_DeduplicatesAfterParsingKeepingFirstOrder}. */
    @Test
    void deduplicatesAfterParsingKeepingFirstOrder() {
        Validation v = new Validation();
        String upper = "00000000-0000-4000-8000-00000000000A";
        String lower = "00000000-0000-4000-8000-00000000000a";
        List<UUID> got = Ids.parse(v, List.of(upper, uuidN(5), lower, uuidN(5)), UUID::parse).orElseThrow();
        assertFalse(v.hasErrors());
        assertEquals(List.of(lower, uuidN(5)), got.stream().map(UUID::toString).toList());
    }

    /** {@code TestParseIDs_EmptyIsAnEmptyNonNilList}. */
    @Test
    void emptyIsAnEmptyList() {
        Validation v = new Validation();
        assertEquals(Optional.of(List.of()), Ids.parse(v, List.of(""), UUID::parse));
        assertEquals(Optional.of(List.of()), Ids.parse(v, List.of(), UUID::parse));
        assertFalse(v.hasErrors());
    }

    /** {@code TestParseIDs_MalformedGivesOneFormatError}. */
    @Test
    void malformedGivesOneFormatError() {
        Validation v = new Validation();
        assertEquals(Optional.empty(), Ids.parse(v, List.of("junk,other," + uuidN(1)), UUID::parse));
        assertEquals(List.of("ids/format"), codes(v));
        assertEquals("validation failed: ids: invalid id: junk", v.error().orElseThrow().getMessage());
        assertEquals(List.of(new FieldError("ids", "format", "invalid id: junk")), v.error().orElseThrow().errors());
    }

    /** {@code TestParseIDs_ZeroIdentityIsAFormatError}. */
    @Test
    void zeroIdentityIsAFormatError() {
        Validation v = new Validation();
        assertEquals(Optional.empty(), Ids.parse(v, List.of("00000000-0000-0000-0000-000000000000"), UUID::parse));
        assertEquals(List.of("ids/format"), codes(v));
    }

    /** {@code TestParseIDs_ExactlyTheMaximumPasses}. */
    @Test
    void exactlyTheMaximumPasses() {
        Validation v = new Validation();
        assertEquals(1000, Ids.parse(v, many(1000), UUID::parse).orElseThrow().size());
        assertFalse(v.hasErrors());
    }

    /** {@code TestParseIDs_OneOverTheMaximumIsARangeError}. */
    @Test
    void oneOverTheMaximumIsARangeError() {
        Validation v = new Validation();
        assertEquals(Optional.empty(), Ids.parse(v, many(1001), UUID::parse));
        assertEquals(List.of("ids/range"), codes(v));
        assertEquals("validation failed: ids: at most 1000 ids", v.error().orElseThrow().getMessage());
    }

    /** {@code TestParseIDs_DuplicatesDoNotCountTowardsTheMaximum}. */
    @Test
    void duplicatesDoNotCountTowardsTheMaximum() {
        Validation v = new Validation();
        List<String> raw = many(1000);
        raw.add(uuidN(0));
        assertEquals(1000, Ids.parse(v, raw, UUID::parse).orElseThrow().size());
        assertFalse(v.hasErrors());
    }

    /** Qué cuenta como «no se interpreta» y qué sigue su curso (divergencia 45). */
    @Test
    void onlyDomainAndArgumentFailuresAreFormatErrors() {
        Validation v = new Validation();
        assertEquals(Optional.empty(), Ids.<UUID>parse(v, List.of("x"), s -> {
            throw new IllegalArgumentException("nope");
        }));
        assertEquals(Optional.empty(), Ids.<UUID>parse(v, List.of("y"), s -> {
            throw new ValidationException("nope");
        }));
        assertEquals(Optional.empty(), Ids.<UUID>parse(v, List.of("z"), s -> {
            throw new InvalidIdentityException("nope");
        }));
        assertEquals(List.of("ids/format", "ids/format", "ids/format"), codes(v));
        assertThrows(IllegalStateException.class, () -> Ids.<UUID>parse(v, List.of("x"), s -> {
            throw new IllegalStateException("a bug, not bad input");
        }));
        assertThrows(NullPointerException.class, () -> Ids.parse(null, List.of(), UUID::parse));
        assertThrows(NullPointerException.class, () -> Ids.parse(v, null, UUID::parse));
        assertThrows(NullPointerException.class, () -> Ids.<UUID>parse(v, List.of(), null));
    }
}
