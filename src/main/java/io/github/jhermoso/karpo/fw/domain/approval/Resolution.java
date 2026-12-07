package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Optional;

/**
 * La carga común de los eventos de resolución: lleva la acción, el objetivo y lo pedido para que
 * el suscriptor pueda aplicarla sin volver a leer la solicitud. En Go es un struct incrustado en
 * los tres eventos; aquí, una interfaz sellada que los tres implementan con los mismos campos.
 */
public sealed interface Resolution extends Event permits Approved, Rejected, Cancelled {

    /** Empresa. */
    UUID company();

    /** Acción pedida. */
    Action action();

    /** Objetivo. */
    Target target();

    /** Lo pedido, en JSON. */
    Optional<RawJson> payload();

    /** Party del solicitante. */
    UUID requestedBy();

    /** Party de quien resolvió (o canceló). */
    UUID resolvedBy();

    /** Comentario de la resolución. */
    Optional<String> comment();
}
