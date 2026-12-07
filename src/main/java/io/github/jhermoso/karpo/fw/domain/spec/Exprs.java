package io.github.jhermoso.karpo.fw.domain.spec;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** Operaciones sobre árboles de expresiones: recorrerlos y escribirlos. */
public final class Exprs {

    private Exprs() {
    }

    /**
     * Recorre {@code e} en profundidad y llama a {@code visit} en cada nodo. Si {@code visit}
     * devuelve falso, se saltan los hijos de ese nodo.
     */
    public static void walk(Expr e, Predicate<Expr> visit) {
        Objects.requireNonNull(e, "e");
        if (!visit.test(e)) {
            return;
        }
        switch (e) {
            case AndExpr and -> and.exprs().forEach(c -> walk(c, visit));
            case OrExpr or -> or.exprs().forEach(c -> walk(c, visit));
            case NotExpr not -> walk(not.expr(), visit);
            case AnyExpr any -> walk(any.where(), visit);
            case Compare _, Const _, CustomExpr _ -> { }
        }
    }

    /** Presenta {@code e} como una cadena legible, para trazas y mensajes de error. */
    public static String format(Expr e) {
        Objects.requireNonNull(e, "e");
        StringBuilder b = new StringBuilder();
        format(b, e);
        return b.toString();
    }

    private static void format(StringBuilder b, Expr e) {
        switch (e) {
            case Const c -> b.append(c.value() ? "TRUE" : "FALSE");
            case Compare c -> {
                b.append(c.field()).append(' ').append(c.op().text());
                c.value().ifPresent(v -> formatValue(b.append(' '), v));
            }
            case AndExpr and -> formatList(b, "AND", and.exprs(), "TRUE");
            case OrExpr or -> formatList(b, "OR", or.exprs(), "FALSE");
            case NotExpr not -> {
                b.append("NOT (");
                format(b, not.expr());
                b.append(')');
            }
            case AnyExpr any -> {
                b.append("ANY ").append(any.collection()).append(" (");
                format(b, any.where());
                b.append(')');
            }
            case CustomExpr custom -> formatValue(b.append(custom.name()), custom.args());
        }
    }

    private static void formatList(StringBuilder b, String op, List<Expr> exprs, String empty) {
        if (exprs.isEmpty()) {
            b.append(empty);
            return;
        }
        b.append('(');
        for (int i = 0; i < exprs.size(); i++) {
            if (i > 0) {
                b.append(' ').append(op).append(' ');
            }
            format(b, exprs.get(i));
        }
        b.append(')');
    }

    private static void formatValue(StringBuilder b, Object value) {
        switch (value) {
            case String s -> b.append(GoText.quote(s));
            case BigDecimal d -> b.append(d.toPlainString());
            case Collection<?> values -> {
                b.append('[');
                String sep = "";
                for (Object v : values) {
                    formatValue(b.append(sep), v);
                    sep = ", ";
                }
                b.append(']');
            }
            default -> b.append(value);
        }
    }
}
