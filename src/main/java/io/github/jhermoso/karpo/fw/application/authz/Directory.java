package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.Optional;

/** De dónde sale lo que cada sujeto tiene concedido. Debe admitir llamadas desde varios hilos. */
@FunctionalInterface
public interface Directory {

    /** El sujeto con ese id; vacío si no existe. Un fallo de la fuente se lanza. */
    Optional<Subject> subject(Context ctx, UUID id);
}
