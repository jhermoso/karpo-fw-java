package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.List;
import java.util.Objects;

/**
 * Regla de negocio con nombre cuya traducción aporta cada adaptador. Los adaptadores que no conocen
 * {@code name} deben fallar con {@code UnsupportedException}.
 */
public record CustomExpr(String name, List<Object> args) implements Expr {

    public CustomExpr {
        Objects.requireNonNull(name, "name");
        args = List.copyOf(args);
    }
}
