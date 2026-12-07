package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.List;

/** Se cumple cuando se cumple al menos una expresión hija (falso si está vacía). */
public record OrExpr(List<Expr> exprs) implements Expr {

    public OrExpr {
        exprs = List.copyOf(exprs);
    }
}
