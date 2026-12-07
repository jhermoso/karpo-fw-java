package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Compara un campo lógico con un valor. {@code field} es el nombre lógico (de dominio) que declara
 * el campo tipado; los adaptadores lo traducen a una columna física.
 *
 * <p>El valor está vacío si y sólo si el operador es {@link Op#IS_NULL} o {@link Op#IS_NOT_NULL}.
 * Para {@link Op#IN} y {@link Op#NOT_IN} el valor es una {@code List<Object>} inmutable.
 *
 * @throws IllegalArgumentException si el valor no es coherente con el operador
 */
public record Compare(String field, Op op, Optional<Object> value) implements Expr {

    public Compare {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(op, "op");
        Objects.requireNonNull(value, "value");
        boolean unary = op == Op.IS_NULL || op == Op.IS_NOT_NULL;
        if (unary != value.isEmpty()) {
            throw new IllegalArgumentException(unary
                ? "operator " + op + " takes no value"
                : "operator " + op + " requires a value");
        }
        if (op == Op.IN || op == Op.NOT_IN) {
            if (!(value.get() instanceof Collection<?> values)) {
                throw new IllegalArgumentException("operator " + op + " requires a collection of values");
            }
            value = Optional.of(List.copyOf(values));
        }
    }

    static Compare of(String field, Op op, Object value) {
        return new Compare(field, op, Optional.of(value));
    }

    static Compare unary(String field, Op op) {
        return new Compare(field, op, Optional.empty());
    }
}
