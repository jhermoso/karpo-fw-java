package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DomainExceptionTest {

    /** El subcentinela de la forma 4: approval.ErrPending envuelve ErrConflict. */
    static final class PendingException extends ConflictException {
        PendingException() {
            super("approval.pending: there is already a pending request");
        }
    }

    /** El traductor que tendrá la capa HTTP: un switch exhaustivo, sin default, sobre las ocho categorías. */
    static String classify(DomainException e) {
        return switch (e) {
            case NotFoundException _ -> "not found";
            case ConflictException _ -> "conflict";
            case ValidationException _ -> "validation failed";
            case RuleViolationException _ -> "business rule violated";
            case UnauthorizedException _ -> "unauthorized";
            case ForbiddenException _ -> "forbidden";
            case InvalidIdentityException _ -> "invalid identity";
            case UnsupportedException _ -> "unsupported";
        };
    }

    @Test
    void matchSentinels() {
        PartyId id = new PartyId(UUID.generate());
        assertInstanceOf(NotFoundException.class, new NotFoundException("x", id));
        assertInstanceOf(ConflictException.class, new ConflictException("x", id, 3, "stale"));
        assertInstanceOf(RuleViolationException.class, new RuleViolationException("c", "m"));
        // El &domain.ValidationError{} de Go: sin errores de campo, coincide con la categoría.
        ValidationException empty = new ValidationException();
        assertInstanceOf(ValidationException.class, empty);
        assertTrue(empty.errors().isEmpty());
        for (DomainException e : List.of(new NotFoundException("x", id), new ConflictException("x", id, 3, "stale"),
            new RuleViolationException("c", "m"), empty)) {
            assertInstanceOf(DomainException.class, e);
            assertInstanceOf(RuntimeException.class, e);
        }
    }

    static Stream<Arguments> categories() {
        return Stream.of(
            Arguments.of("not found", (Supplier<DomainException>) NotFoundException::new,
                (Function<String, DomainException>) NotFoundException::new),
            Arguments.of("conflict", (Supplier<DomainException>) ConflictException::new,
                (Function<String, DomainException>) ConflictException::new),
            Arguments.of("validation failed", (Supplier<DomainException>) ValidationException::new,
                (Function<String, DomainException>) ValidationException::new),
            Arguments.of("business rule violated", (Supplier<DomainException>) RuleViolationException::new,
                (Function<String, DomainException>) RuleViolationException::new),
            Arguments.of("unauthorized", (Supplier<DomainException>) UnauthorizedException::new,
                (Function<String, DomainException>) UnauthorizedException::new),
            Arguments.of("forbidden", (Supplier<DomainException>) ForbiddenException::new,
                (Function<String, DomainException>) ForbiddenException::new),
            Arguments.of("invalid identity", (Supplier<DomainException>) InvalidIdentityException::new,
                (Function<String, DomainException>) InvalidIdentityException::new),
            Arguments.of("unsupported", (Supplier<DomainException>) UnsupportedException::new,
                (Function<String, DomainException>) UnsupportedException::new));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("categories")
    void bareAndDetailFormsOfEveryCategory(String sentinel, Supplier<DomainException> bare,
                                           Function<String, DomainException> withDetail) {
        DomainException naked = bare.get();
        assertEquals(sentinel, naked.getMessage(), "form 3: the bare sentinel");
        assertEquals(sentinel, classify(naked));

        DomainException detailed = withDetail.apply("envelope without id");
        assertEquals(sentinel + ": envelope without id", detailed.getMessage(), "form 2: sentinel with free text");
        assertEquals(sentinel, classify(detailed));
        assertEquals(naked.getClass(), detailed.getClass());

        assertThrows(NullPointerException.class, () -> withDetail.apply(null));
    }

    @Test
    void notFoundWithData() {
        NotFoundException e = new NotFoundException("parties.party", "a\"b\nc");
        assertEquals("parties.party \"a\\\"b\\nc\" not found", e.getMessage());
        assertEquals(Optional.of("parties.party"), e.kind());
        assertEquals(Optional.of("a\"b\nc"), e.id());
        assertEquals("not found", classify(e));

        PartyId id = new PartyId(UUID.parse("0190a5f4-abcd-7000-8000-000000000001"));
        NotFoundException typed = new NotFoundException("x", id);
        assertEquals("x \"0190a5f4-abcd-7000-8000-000000000001\" not found", typed.getMessage());
        assertEquals(Optional.of("0190a5f4-abcd-7000-8000-000000000001"), typed.id());

        assertThrows(NullPointerException.class, () -> new NotFoundException(null, id));
        assertThrows(NullPointerException.class, () -> new NotFoundException("x", null));
    }

    @Test
    void conflictWithData() {
        ConflictException e = new ConflictException("parties.party", "a\"b\nc", 3, "stale");
        assertEquals("parties.party \"a\\\"b\\nc\" conflict (expected version 3): stale", e.getMessage());
        assertEquals(Optional.of("parties.party"), e.kind());
        assertEquals(Optional.of("a\"b\nc"), e.id());
        assertEquals(OptionalLong.of(3), e.expectedVersion());
        assertEquals(Optional.of("stale"), e.reason());

        assertThrows(NullPointerException.class, () -> new ConflictException(null, "id", 0, "r"));
        assertThrows(NullPointerException.class, () -> new ConflictException("k", null, 0, "r"));
        assertThrows(NullPointerException.class, () -> new ConflictException("k", "id", 0, null));
    }

    @Test
    void validationWithData() {
        List<FieldError> errors = new ArrayList<>(List.of(new FieldError("amount", "range", "amount must not be negative"),
            new FieldError("currency", "format", "currency must be ISO 4217")));
        ValidationException e = new ValidationException(errors);
        assertEquals("validation failed: amount: amount must not be negative; currency: currency must be ISO 4217",
            e.getMessage());
        errors.clear();
        assertEquals(2, e.errors().size(), "the list is copied");
        assertThrows(UnsupportedOperationException.class, () -> e.errors().remove(0));

        assertEquals("validation failed: a: m",
            new ValidationException(List.of(new FieldError("a", "c", "m"))).getMessage());
        assertThrows(IllegalArgumentException.class, () -> new ValidationException(List.of()));
    }

    @Test
    void ruleViolationWithData() {
        RuleViolationException e = new RuleViolationException("money.currency_mismatch", "cannot combine EUR and USD");
        assertEquals("money.currency_mismatch: cannot combine EUR and USD", e.getMessage());
        assertEquals(Optional.of("money.currency_mismatch"), e.code());
        assertEquals(Optional.of("cannot combine EUR and USD"), e.message());
        assertThrows(NullPointerException.class, () -> new RuleViolationException(null, "m"));
        assertThrows(NullPointerException.class, () -> new RuleViolationException("c", null));
    }

    @Test
    void accessorsAreEmptyInTheFormsWithoutData() {
        for (NotFoundException e : List.of(new NotFoundException(), new NotFoundException("detail"))) {
            assertEquals(Optional.empty(), e.kind());
            assertEquals(Optional.empty(), e.id());
        }
        for (ConflictException e : List.of(new ConflictException(), new ConflictException("detail"), new PendingException())) {
            assertEquals(Optional.empty(), e.kind());
            assertEquals(Optional.empty(), e.id());
            assertEquals(OptionalLong.empty(), e.expectedVersion());
            assertEquals(Optional.empty(), e.reason());
        }
        for (ValidationException e : List.of(new ValidationException(), new ValidationException("detail"))) {
            assertEquals(List.of(), e.errors());
        }
        for (RuleViolationException e : List.of(new RuleViolationException(), new RuleViolationException("detail"))) {
            assertEquals(Optional.empty(), e.code());
            assertEquals(Optional.empty(), e.message());
        }
    }

    @Test
    void aSubSentinelIsCaughtAsItselfAsItsCategoryAndAsADomainException() {
        assertEquals("conflict: approval.pending: there is already a pending request", new PendingException().getMessage());
        assertEquals("conflict", classify(new PendingException()));

        List<String> caught = new ArrayList<>();
        try {
            throw new PendingException();
        } catch (PendingException e) {
            caught.add("pending");
        }
        try {
            throw new PendingException();
        } catch (ConflictException e) {
            caught.add("conflict");
        }
        try {
            throw new PendingException();
        } catch (DomainException e) {
            caught.add("domain");
        }
        assertEquals(List.of("pending", "conflict", "domain"), caught);
    }

    @Test
    void domainExceptionsKeepTheirStackTrace() {
        assertTrue(new NotFoundException().getStackTrace().length > 0);
    }
}
