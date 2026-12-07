package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Un cambio auditado de un campo.
 *
 * @param field el nombre del campo
 * @param oldValue el valor anterior, si lo había
 * @param newValue el valor nuevo, si lo hay
 */
public record FieldChange(String field, Optional<Object> oldValue, Optional<Object> newValue) {

    /** Ningún componente puede ser null. */
    public FieldChange {
        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(oldValue, "oldValue");
        Objects.requireNonNull(newValue, "newValue");
    }

    /**
     * Compara dos instantáneas y devuelve los campos cambiados ordenados por nombre. Un campo que
     * sólo está en after es un alta; uno que sólo está en before, una baja. Los mapas no pueden
     * ser null; un valor null dentro de ellos cuenta como ausencia de valor.
     */
    public static List<FieldChange> diff(Map<String, ?> before, Map<String, ?> after) {
        List<FieldChange> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : after.entrySet()) {
            String k = e.getKey();
            Object nv = e.getValue();
            if (!before.containsKey(k) || !equalValue(before.get(k), nv)) {
                out.add(new FieldChange(k, Optional.ofNullable(before.get(k)), Optional.ofNullable(nv)));
            }
        }
        for (Map.Entry<String, ?> e : before.entrySet()) {
            if (!after.containsKey(e.getKey())) {
                out.add(new FieldChange(e.getKey(), Optional.ofNullable(e.getValue()), Optional.empty()));
            }
        }
        out.sort((a, b) -> GoText.compareCodePoints(a.field(), b.field()));
        return List.copyOf(out);
    }

    /**
     * Dice si dos valores de instantánea son el mismo: null sólo iguala a null; dos decimales se
     * comparan por valor numérico (10.0 y 10.00 no son un cambio); el resto, con su equals, y los
     * arrays por contenido.
     */
    static boolean equalValue(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.deepEquals(a, b);
    }
}
