package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Objects;

/**
 * Se cumple cuando al menos un elemento de la colección hija nombrada cumple {@code where}. Los
 * adaptadores SQL lo traducen a {@code EXISTS (SELECT 1 FROM hija WHERE fk = padre.id AND ...)}.
 */
public record AnyExpr(String collection, Expr where) implements Expr {

    public AnyExpr {
        Objects.requireNonNull(collection, "collection");
        Objects.requireNonNull(where, "where");
    }
}
