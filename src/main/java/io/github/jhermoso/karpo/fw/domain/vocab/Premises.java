package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;

/**
 * Dice en qué punto de la calle está una dirección, en las piezas que los formularios españoles
 * piden una a una: "Mayor 5 bis, bloque 2, portal A, escalera B, 3.º izquierda". Todas opcionales:
 * la pieza que no se da es la cadena vacía. Una dirección que las tiene deja sólo el nombre de la
 * calle en su primera línea.
 *
 * <p>El constructor no valida: {@link #normalized()} recorta las piezas y comprueba su longitud.
 *
 * @param number número de la calle: "5", "5-7", "s/n", "km 12,5"
 * @param qualifier lo que sigue al número: "bis", "duplicado"
 * @param door puerta o letra: "izquierda", "B"
 */
public record Premises(String number, String qualifier, String block, String portal, String staircase, String floor,
                       String door) {

    /** La longitud máxima de una pieza, en caracteres. */
    public static final int MAX_PIECE = 10;

    public Premises {
        Objects.requireNonNull(number, "number");
        Objects.requireNonNull(qualifier, "qualifier");
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(portal, "portal");
        Objects.requireNonNull(staircase, "staircase");
        Objects.requireNonNull(floor, "floor");
        Objects.requireNonNull(door, "door");
    }

    /** Dice si no se ha dado ninguna pieza. */
    public boolean isZero() {
        return number.isEmpty() && qualifier.isEmpty() && block.isEmpty() && portal.isEmpty() && staircase.isEmpty()
            && floor.isEmpty() && door.isEmpty();
    }

    /** Como {@link #normalized(String)} sin prefijo. */
    public Premises normalized() {
        return normalized("");
    }

    /**
     * Recorta las piezas y colapsa sus espacios. Cada pieza admite como mucho {@link #MAX_PIECE}
     * caracteres; los errores nombran el campo bajo el prefijo ("address.floor").
     */
    public Premises normalized(String prefix) {
        Premises p = new Premises(GoText.collapseSpaces(number), GoText.collapseSpaces(qualifier),
            GoText.collapseSpaces(block), GoText.collapseSpaces(portal), GoText.collapseSpaces(staircase),
            GoText.collapseSpaces(floor), GoText.collapseSpaces(door));
        String dotted = prefix.isEmpty() ? "" : prefix + ".";
        Validation v = new Validation();
        checkPiece(v, dotted + "number", p.number);
        checkPiece(v, dotted + "numberQualifier", p.qualifier);
        checkPiece(v, dotted + "block", p.block);
        checkPiece(v, dotted + "portal", p.portal);
        checkPiece(v, dotted + "staircase", p.staircase);
        checkPiece(v, dotted + "floor", p.floor);
        checkPiece(v, dotted + "door", p.door);
        v.throwIfInvalid();
        return p;
    }

    private static void checkPiece(Validation v, String field, String value) {
        v.require(GoText.runeCount(value) <= MAX_PIECE, field, "length", "too long");
    }

    /** Escribe las piezas a la manera española, para ir detrás del nombre de la calle. */
    @Override
    public String toString() {
        StringBuilder out = new StringBuilder(GoText.trimSpace(number + " " + qualifier));
        appendPiece(out, "bloque", block);
        appendPiece(out, "portal", portal);
        appendPiece(out, "escalera", staircase);
        appendPiece(out, "planta", floor);
        appendPiece(out, "puerta", door);
        return out.toString();
    }

    private static void appendPiece(StringBuilder out, String label, String value) {
        if (value.isEmpty()) {
            return;
        }
        if (!out.isEmpty()) {
            out.append(", ");
        }
        out.append(label).append(' ').append(value);
    }
}
