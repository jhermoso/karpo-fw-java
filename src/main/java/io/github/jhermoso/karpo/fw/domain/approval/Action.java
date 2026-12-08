package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;

/**
 * El nombre estable de la acción que se pide, en tres segmentos en minúsculas {@code
 * {contexto}.{recurso}.{verbo}} (por ejemplo {@code purchases.supplier.block}). Se persiste: no se
 * renombra.
 *
 * <p>El constructor <strong>no valida</strong> (en Go es un {@code string} con tipo): valida
 * {@link #parse(String)}, y {@code Request.create} la vuelve a comprobar.
 *
 * @param value el nombre
 */
public record Action(String value) {

    /** Sólo rechaza {@code null}. */
    public Action {
        Objects.requireNonNull(value, "value");
    }

    /**
     * Valida un nombre de acción: tres segmentos de {@code [a-z][a-z0-9_]*}.
     *
     * @throws ValidationException si no tiene tres segmentos o alguno no es válido
     */
    public static Action parse(String s) {
        Objects.requireNonNull(s, "s");
        String[] parts = s.split("\\.", -1);
        if (parts.length != 3) {
            throw new ValidationException("action " + GoText.quote(s) + " must be {context}.{resource}.{verb}");
        }
        for (String p : parts) {
            if (!validSegment(p)) {
                throw new ValidationException(
                        "action " + GoText.quote(s) + " has an invalid segment " + GoText.quote(p));
            }
        }
        return new Action(s);
    }

    /** ¿Es {@code p} un segmento {@code [a-z][a-z0-9_]*}? */
    static boolean validSegment(String p) {
        if (p.isEmpty() || p.charAt(0) < 'a' || p.charAt(0) > 'z') {
            return false;
        }
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if ((c < 'a' || c > 'z') && (c < '0' || c > '9') && c != '_') {
                return false;
            }
        }
        return true;
    }

    /** El contexto, el recurso y el verbo; vacío si el nombre no tiene tres partes. */
    public Optional<Segments> segments() {
        String[] parts = value.split("\\.", 3);
        if (parts.length != 3) {
            return Optional.empty();
        }
        return Optional.of(new Segments(parts[0], parts[1], parts[2]));
    }

    /**
     * Las tres partes de una acción.
     *
     * @param context el contexto
     * @param resource el recurso
     * @param verb el verbo
     */
    public record Segments(String context, String resource, String verb) {
    }

    @Override
    public String toString() {
        return value;
    }
}
