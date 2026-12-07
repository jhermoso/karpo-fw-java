package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.List;

/** Se cumple cuando se cumplen todas las expresiones hijas (cierto si está vacía). */
public record AndExpr(List<Expr> exprs) implements Expr {

    public AndExpr {
        exprs = List.copyOf(exprs);
    }
}
