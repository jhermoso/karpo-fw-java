package io.github.jhermoso.karpo.fw.application.pipeline;

import io.github.jhermoso.karpo.fw.domain.RawJson;
import java.util.Objects;

/**
 * Lo que guarda el almacén de idempotencia de una petición procesada: la huella de la petición
 * que produjo el resultado, y el resultado.
 *
 * @param request la huella
 * @param result el resultado
 */
record Stored(String request, RawJson result) {

    Stored {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(result, "result");
    }
}
