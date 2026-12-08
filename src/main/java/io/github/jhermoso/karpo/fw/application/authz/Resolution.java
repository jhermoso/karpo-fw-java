package io.github.jhermoso.karpo.fw.application.authz;

import io.github.jhermoso.karpo.fw.domain.ForbiddenException;
import io.github.jhermoso.karpo.fw.domain.UnauthorizedException;
import java.util.Objects;
import java.util.Optional;

/**
 * Lo que dice un {@link Resolver}: permitido (con su contexto), denegado o indeterminado (con su motivo).
 *
 * @param outcome el resultado
 * @param context el contexto de autorización; presente si y sólo si está permitido
 * @param reason el motivo, si no está permitido
 */
public record Resolution(Outcome outcome, Optional<AuthorizationContext> context, Optional<String> reason) {

    public static final String REASON_INCOMPLETE_PRINCIPAL = "incomplete-principal";
    public static final String REASON_UNKNOWN_SUBJECT = "unknown-subject";
    public static final String REASON_INACTIVE_USER = "inactive-user";
    public static final String REASON_LOCKED_USER = "locked-user";
    public static final String REASON_UNKNOWN_SERVICE = "unknown-service-principal";

    public Resolution {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(reason, "reason");
        if ((outcome == Outcome.ALLOW) != context.isPresent()) {
            throw new IllegalArgumentException("authz: a resolution carries a context if and only if it allows");
        }
    }

    public static Resolution allowed(AuthorizationContext context) {
        return new Resolution(Outcome.ALLOW, Optional.of(context), Optional.empty());
    }

    public static Resolution denied(String reason) {
        return new Resolution(Outcome.DENY, Optional.empty(), Optional.of(reason).filter(r -> !r.isEmpty()));
    }

    public static Resolution undetermined(String reason) {
        return new Resolution(Outcome.INDETERMINATE, Optional.empty(), Optional.of(reason).filter(r -> !r.isEmpty()));
    }

    /**
     * La excepción que corresponde a una resolución que no permite: no autenticado si el principal
     * estaba incompleto, prohibido si se denegó por otro motivo, e indeterminado si no se pudo saber.
     */
    public Optional<RuntimeException> error() {
        String why = reason.orElse("");
        return switch (outcome) {
            case ALLOW -> Optional.empty();
            case DENY -> Optional.of(why.equals(REASON_INCOMPLETE_PRINCIPAL)
                    ? new UnauthorizedException(why)
                    : new ForbiddenException(why));
            case INDETERMINATE -> Optional.of(new IndeterminateException(why));
        };
    }

    /** El contexto, o la excepción de {@link #error()}. */
    public AuthorizationContext orThrow() {
        Optional<RuntimeException> error = error();
        if (error.isPresent()) {
            throw error.get();
        }
        return context.orElseThrow();
    }
}
