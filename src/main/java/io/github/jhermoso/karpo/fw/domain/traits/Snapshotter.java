package io.github.jhermoso.karpo.fw.domain.traits;

import java.util.Map;

/**
 * Lo implementan los agregados que exponen los campos a auditar como un mapa plano de valores
 * comparables (cadenas, números, booleanos, identificadores...). La capa de aplicación compara las
 * instantáneas tomadas antes y después de una orden con {@link FieldChange#diff} para registrar
 * los cambios campo a campo.
 */
public interface Snapshotter {

    /** La instantánea de los campos auditados. */
    Map<String, Object> auditSnapshot();
}
