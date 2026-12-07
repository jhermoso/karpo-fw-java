package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Money;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ValidationTest {

    @Test
    void accumulatesAndMerges() {
        ValidationException ve = assertThrows(ValidationException.class, () -> new Money(-1, "EURO"));
        assertEquals(2, ve.errors().size(), "expected two field errors");

        Validation outer = new Validation();
        outer.merge("price", ve);
        outer.merge("note", new Exception("too long"));
        ValidationException merged = outer.error().orElseThrow();
        assertEquals(3, merged.errors().size());
        assertEquals(new FieldError("price.amount", "range", "amount must not be negative"), merged.errors().get(0));
        assertEquals(new FieldError("price.currency", "format", "currency must be ISO 4217"), merged.errors().get(1));
        assertEquals(new FieldError("note", "invalid", "too long"), merged.errors().get(2));

        Validation none = new Validation();
        assertEquals(Optional.empty(), none.error(), "empty validation must be empty");
        assertFalse(none.hasErrors());
    }

    @Test
    void addAndRequire() {
        Validation v = new Validation();
        assertTrue(v.require(true, "a", "c", "m"));
        assertFalse(v.hasErrors());
        assertFalse(v.require(false, "a", "c", "m"));
        assertTrue(v.hasErrors());
        v.add("b", "d", "n");
        assertEquals(List.of(new FieldError("a", "c", "m"), new FieldError("b", "d", "n")), v.error().orElseThrow().errors());
    }

    @Test
    void mergeWithEmptyPrefixKeepsTheFieldNames() {
        Validation v = new Validation();
        v.merge("", new ValidationException(List.of(new FieldError("amount", "range", "bad"))));
        assertEquals(List.of(new FieldError("amount", "range", "bad")), v.error().orElseThrow().errors());
    }

    @Test
    void mergeOfAValidationExceptionWithoutFieldErrorsIsAnInvalidEntry() {
        Validation v = new Validation();
        v.merge("envelope", new ValidationException("envelope without id"));
        v.merge("bare", new ValidationException());
        assertEquals(List.of(
            new FieldError("envelope", "invalid", "validation failed: envelope without id"),
            new FieldError("bare", "invalid", "validation failed")), v.error().orElseThrow().errors());
    }

    @Test
    void mergeOfAnExceptionWithoutMessageUsesItsText() {
        Validation v = new Validation();
        v.merge("x", new IllegalStateException());
        assertEquals(List.of(new FieldError("x", "invalid", "java.lang.IllegalStateException")), v.error().orElseThrow().errors());
        assertThrows(NullPointerException.class, () -> v.merge(null, new Exception("e")));
        assertThrows(NullPointerException.class, () -> v.merge("x", null));
    }

    @Test
    void attempt() {
        Validation v = new Validation();
        assertEquals(Optional.of(new Money(5, "EUR")), v.attempt("price", () -> new Money(5, "EUR")));
        assertFalse(v.hasErrors());

        assertEquals(Optional.empty(), v.attempt("price", () -> new Money(-1, "EUR")));
        assertEquals(List.of(new FieldError("price.amount", "range", "amount must not be negative")),
            v.error().orElseThrow().errors());

        // Otra excepción de dominio entra como «invalid».
        Optional<Money> none = v.attempt("rule", () -> {
            throw new RuleViolationException("c", "m");
        });
        assertEquals(Optional.empty(), none);
        assertEquals(new FieldError("rule", "invalid", "c: m"), v.error().orElseThrow().errors().get(1));

        // Lo que no es de dominio sale tal cual.
        IllegalStateException boom = new IllegalStateException("boom");
        assertSame(boom, assertThrows(IllegalStateException.class, () -> v.attempt("x", () -> {
            throw boom;
        })));
        assertEquals(2, v.error().orElseThrow().errors().size());
        assertThrows(NullPointerException.class, () -> v.attempt(null, () -> 1));
    }

    @Test
    void throwIfInvalid() {
        Validation v = new Validation();
        v.throwIfInvalid();
        v.add("a", "c", "m");
        ValidationException e = assertThrows(ValidationException.class, v::throwIfInvalid);
        assertEquals(List.of(new FieldError("a", "c", "m")), e.errors());
    }

    @Test
    void errorCopiesTheAccumulatedErrors() {
        Validation v = new Validation();
        v.add("a", "c", "m");
        ValidationException first = v.error().orElseThrow();
        v.add("b", "c", "m");
        assertEquals(1, first.errors().size());
        assertEquals(2, v.error().orElseThrow().errors().size());
    }

    @Test
    void fieldErrorRejectsNull() {
        assertThrows(NullPointerException.class, () -> new FieldError(null, "c", "m"));
        assertThrows(NullPointerException.class, () -> new FieldError("f", null, "m"));
        assertThrows(NullPointerException.class, () -> new FieldError("f", "c", null));
    }
}
