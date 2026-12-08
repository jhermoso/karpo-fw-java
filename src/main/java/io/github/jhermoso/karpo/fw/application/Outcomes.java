package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.InvalidIdentityException;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.util.Objects;

/** El desenlace de un caso de uso, como etiqueta de métricas y registros. */
public final class Outcomes {

    public static final String OK = "ok";
    public static final String VALIDATION = "validation";
    public static final String RULE = "rule";
    public static final String NOT_FOUND = "not_found";
    public static final String CONFLICT = "conflict";
    public static final String UNAUTHORIZED = "unauthorized";
    public static final String FORBIDDEN = "forbidden";
    public static final String ERROR = "error";

    private Outcomes() {
    }

    /**
     * El desenlace de un fallo. Mira sólo el tipo de la excepción recibida, nunca sus causas: una
     * excepción de dominio envuelta en otra cosa es {@link #ERROR}. Sin fallo, el desenlace es
     * {@link #OK}.
     */
    public static String of(Throwable error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case ValidationException e -> VALIDATION;
            case InvalidIdentityException e -> VALIDATION;
            case RuleViolationException e -> RULE;
            case NotFoundException e -> NOT_FOUND;
            case ConflictException e -> CONFLICT;
            case UnauthorizedException e -> UNAUTHORIZED;
            case ForbiddenException e -> FORBIDDEN;
            default -> ERROR; // también IndeterminateException: no saber no es un rechazo
        };
    }
}
