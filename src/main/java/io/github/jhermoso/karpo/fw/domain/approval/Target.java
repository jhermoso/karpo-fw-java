package io.github.jhermoso.karpo.fw.domain.approval;

import java.util.Objects;

/**
 * Aquello sobre lo que actúa la acción (por ejemplo, tipo {@code purchases.supplier} e id el de la
 * party). No valida al construir: lo valida {@code Request.create}.
 *
 * @param type el tipo del objetivo
 * @param id el id del objetivo
 */
public record Target(String type, String id) {

    /** Sólo rechaza {@code null}. */
    public Target {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
    }
}
