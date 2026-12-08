package io.github.jhermoso.karpo.fw.application.authz;

import java.util.List;

/**
 * Lo que el directorio sabe de un sujeto.
 *
 * @param active si está activo
 * @param locked si está bloqueado
 * @param roles sus roles
 * @param permissions sus permisos
 * @param grants sus concesiones sobre organizaciones
 */
public record Subject(boolean active, boolean locked, List<String> roles, List<Permission> permissions,
        List<Grant> grants) {

    public Subject {
        roles = List.copyOf(roles);
        permissions = List.copyOf(permissions);
        grants = List.copyOf(grants);
    }
}
