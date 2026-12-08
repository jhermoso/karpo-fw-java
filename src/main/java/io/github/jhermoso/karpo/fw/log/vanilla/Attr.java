package io.github.jhermoso.karpo.fw.log.vanilla;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Un atributo de un registro: una clave y su valor (que puede ser {@code null}). */
public record Attr(String key, Object value) {

    /** La clave con la que sale un argumento que no se pudo emparejar. */
    public static final String BAD_KEY = "!BADKEY";

    public Attr {
        Objects.requireNonNull(key, "key");
    }

    /**
     * Empareja los argumentos de una llamada como {@code slog}: una cadena es la clave del
     * argumento que la sigue; un {@code Attr} se toma tal cual; una cadena sin nada detrás, o un
     * argumento que no es ni cadena ni {@code Attr}, sale él solo con la clave {@link #BAD_KEY}.
     */
    public static List<Attr> pairs(Object... args) {
        List<Attr> out = new ArrayList<>(args.length / 2 + 1);
        int i = 0;
        while (i < args.length) {
            Object a = args[i];
            if (a instanceof Attr attr) {
                out.add(attr);
                i++;
            } else if (a instanceof String key && i + 1 < args.length) {
                out.add(new Attr(key, args[i + 1]));
                i += 2;
            } else {
                out.add(new Attr(BAD_KEY, a));
                i++;
            }
        }
        return out;
    }
}
