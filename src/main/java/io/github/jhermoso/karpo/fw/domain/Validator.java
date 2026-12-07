package io.github.jhermoso.karpo.fw.domain;

/**
 * Comprueba un candidato contra reglas que no pertenecen al propio candidato (reglas que dependen
 * del contexto o configurables). Los agregados son siempre válidos por construcción, así que los
 * validadores complementan a los constructores, no los sustituyen. Debe lanzar una
 * {@link ValidationException} o una {@link RuleViolationException}.
 */
@FunctionalInterface
public interface Validator<T> {

    /** Valida {@code candidate}; vuelve sin más si es válido. */
    void validate(T candidate);

    /**
     * Ejecuta todos los validadores y junta sus errores de campo en una sola
     * {@link ValidationException}. La primera excepción que no lleve errores de campo (p. ej. una
     * violación de regla) sale tal cual, en el momento.
     */
    @SafeVarargs
    static <T> void validateAll(T candidate, Validator<? super T>... validators) {
        Validation v = new Validation();
        for (Validator<? super T> validator : validators) {
            try {
                validator.validate(candidate);
            } catch (ValidationException e) {
                if (e.errors().isEmpty()) {
                    throw e;
                }
                v.merge("", e);
            }
        }
        v.throwIfInvalid();
    }
}
