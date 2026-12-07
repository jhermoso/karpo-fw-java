package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class ValidatorTest {

    private static final Validator<String> NOT_EMPTY = s -> {
        if (s.isEmpty()) {
            Validation v = new Validation();
            v.add("value", "required", "required");
            v.throwIfInvalid();
        }
    };

    private static final Validator<String> SHORT = s -> {
        if (s.length() > 3) {
            Validation v = new Validation();
            v.add("value", "length", "too long");
            v.throwIfInvalid();
        }
    };

    private static final Validator<Object> NO_DIGITS = o -> {
        if (o.toString().chars().anyMatch(Character::isDigit)) {
            throw new ValidationException(List.of(new FieldError("value", "format", "no digits")));
        }
    };

    private static final Validator<String> FORBIDDEN = s -> {
        if (s.equals("root")) {
            throw new RuleViolationException("user.reserved", "reserved name");
        }
    };

    @Test
    void validators() {
        Validator.validateAll("ab", NOT_EMPTY, SHORT, FORBIDDEN);

        ValidationException ve = assertThrows(ValidationException.class, () -> Validator.validateAll("abcd", NOT_EMPTY, SHORT));
        assertEquals(1, ve.errors().size(), "expected merged field errors");

        assertThrows(RuleViolationException.class, () -> Validator.validateAll("root", NOT_EMPTY, FORBIDDEN),
            "rule violations are thrown as is");
    }

    @Test
    void validateAllJoinsTheFieldErrorsOfEveryValidator() {
        ValidationException ve = assertThrows(ValidationException.class,
            () -> Validator.validateAll("abcd1", SHORT, NOT_EMPTY, NO_DIGITS));
        assertEquals(List.of(new FieldError("value", "length", "too long"), new FieldError("value", "format", "no digits")),
            ve.errors());
    }

    @Test
    void aRuleViolationCutsTheRunEvenAfterFieldErrors() {
        RuleViolationException e = assertThrows(RuleViolationException.class,
            () -> Validator.validateAll("root", SHORT, FORBIDDEN, NO_DIGITS));
        assertEquals("user.reserved: reserved name", e.getMessage());
    }

    @Test
    void aValidationExceptionWithoutFieldErrorsIsThrownAsIs() {
        ValidationException free = new ValidationException("envelope without id");
        Validator<String> envelope = s -> {
            throw free;
        };
        assertSame(free, assertThrows(ValidationException.class, () -> Validator.validateAll("abcd", SHORT, envelope)));
    }

    @Test
    void noValidatorsIsValid() {
        Validator.validateAll("anything");
    }
}
