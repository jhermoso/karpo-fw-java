package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.Optional;

/** Valida un número de documento normalizado. */
@FunctionalInterface
public interface DocumentRule {

    /** Devuelve el mensaje de error, o vacío si el número es válido. */
    Optional<String> check(String number);
}
