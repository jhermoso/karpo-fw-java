package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.List;
import java.util.Objects;

/**
 * Un servicio que puede llamar a la aplicación, con los permisos que tiene declarados.
 *
 * @param subject el sujeto del servicio
 * @param name su nombre
 * @param permissions sus permisos
 */
public record ServicePrincipal(UUID subject, String name, List<Permission> permissions) {

    public ServicePrincipal {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(name, "name");
        permissions = List.copyOf(permissions);
    }
}
