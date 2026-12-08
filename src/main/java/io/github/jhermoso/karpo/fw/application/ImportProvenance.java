package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Objects;
import java.util.Optional;

/**
 * De dónde viene un dato importado.
 *
 * @param sourceKey la clave del sistema de origen
 * @param runId la ejecución de la importación
 * @param sourceFile el fichero, si lo hubo
 */
public record ImportProvenance(String sourceKey, UUID runId, Optional<String> sourceFile) {

    public ImportProvenance {
        Objects.requireNonNull(sourceKey, "sourceKey");
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(sourceFile, "sourceFile");
    }
}
