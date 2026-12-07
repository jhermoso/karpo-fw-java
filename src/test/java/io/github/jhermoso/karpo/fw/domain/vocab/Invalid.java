package io.github.jhermoso.karpo.fw.domain.vocab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.util.List;
import org.junit.jupiter.api.function.Executable;

/** Comprobaciones de errores de validación comunes a las pruebas del paquete. */
final class Invalid {

    private Invalid() {
    }

    /** Comprueba que la acción lanza una ValidationException con ese único error de campo. */
    static void assertInvalid(String field, String code, String message, Executable action) {
        assertErrors(List.of(new FieldError(field, code, message)), action);
    }

    /** Comprueba que la acción lanza una ValidationException con exactamente esos errores, en orden. */
    static void assertErrors(List<FieldError> expected, Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertEquals(expected, e.errors());
    }

    /** Comprueba sólo la categoría, como isValidation en las pruebas de Go. */
    static void assertValidation(Executable action) {
        assertThrows(ValidationException.class, action);
    }
}
