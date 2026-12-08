package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.DomainException;
import io.github.jhermoso.karpo.fw.domain.Identifier;
import io.github.jhermoso.karpo.fw.domain.PageRequest;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** El filtro {@code ids} de una consulta: una lista de identificadores, separados por comas o repetidos. */
public final class Ids {

    private Ids() {
    }

    /**
     * Interpreta los identificadores de {@code raw}. Cada elemento se parte por comas, cada trozo se
     * recorta y los vacíos se saltan; los repetidos se quitan conservando la primera aparición.
     *
     * <p>Los errores se acumulan en {@code v} (campo {@code ids}): el primer trozo que {@code parse}
     * rechaza —con una {@link DomainException} o una {@link IllegalArgumentException}— o que da un
     * identificador cero, o más de {@link PageRequest#MAX_PAGE_SIZE} identificadores.
     *
     * @return los identificadores, o vacío si se apuntó un error
     */
    public static <T extends Identifier> Optional<List<T>> parse(Validation v, List<String> raw,
            Function<String, T> parse) {
        Objects.requireNonNull(v, "v");
        Objects.requireNonNull(raw, "raw");
        Objects.requireNonNull(parse, "parse");
        Set<T> out = new LinkedHashSet<>();
        for (String chunk : raw) {
            for (String piece : chunk.split(",", -1)) {
                String s = GoText.trimSpace(piece);
                if (s.isEmpty()) {
                    continue;
                }
                T id;
                try {
                    id = parse.apply(s);
                } catch (DomainException | IllegalArgumentException e) {
                    id = null;
                }
                if (id == null || id.isZero()) {
                    v.add("ids", "format", "invalid id: " + s);
                    return Optional.empty();
                }
                out.add(id);
            }
        }
        if (out.size() > PageRequest.MAX_PAGE_SIZE) {
            v.add("ids", "range", "at most " + PageRequest.MAX_PAGE_SIZE + " ids");
            return Optional.empty();
        }
        return Optional.of(List.copyOf(out));
    }
}
