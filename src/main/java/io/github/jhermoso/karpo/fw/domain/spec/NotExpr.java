package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Objects;

/** Niega su expresión hija. */
public record NotExpr(Expr expr) implements Expr {

    public NotExpr {
        Objects.requireNonNull(expr, "expr");
    }
}
