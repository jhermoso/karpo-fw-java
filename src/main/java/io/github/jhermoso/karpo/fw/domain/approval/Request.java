package io.github.jhermoso.karpo.fw.domain.approval;

import io.github.jhermoso.karpo.fw.domain.BaseAggregateRoot;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Una solicitud de aprobación: quién pide qué acción, sobre qué y con qué datos, y cómo se
 * resolvió. Reglas: sólo se resuelve una vez; quien la pidió no la aprueba ni la rechaza (sí puede
 * cancelarla, y sólo él); rechazar exige un comentario.
 *
 * <p><strong>Concurrencia:</strong> como todo agregado, no es seguro entre hilos: se usa confinado
 * a una unidad de trabajo.
 */
public final class Request extends BaseAggregateRoot<RequestID> {

    /** El tipo estable del agregado. */
    public static final String AGGREGATE_TYPE = "approval.request";

    /**
     * El grupo de bloquear y desbloquear: no conviven dos pendientes sobre el mismo objetivo, sea
     * cual sea el sentido.
     */
    public static final String GROUP_BLOCK = "block";

    /** Código de la regla: la solicitud ya está resuelta. */
    public static final String CODE_ALREADY_RESOLVED = "approval.already_resolved";

    /** Código de la regla: el solicitante no resuelve su propia solicitud. */
    public static final String CODE_SELF_RESOLUTION = "approval.self_resolution";

    /** Código de la regla: rechazar exige un comentario. */
    public static final String CODE_COMMENT_REQUIRED = "approval.comment_required";

    /** Código de la regla: sólo cancela el solicitante. */
    public static final String CODE_NOT_REQUESTER = "approval.not_requester";

    private State s;

    private Request(RequestID id, State s) {
        super(AGGREGATE_TYPE, id);
        this.s = s;
    }

    /**
     * Crea una solicitud pendiente y levanta {@link Requested} ({@code New} de Go).
     *
     * @param group grupo de la solicitud ({@code InGroup} de Go); vacío vale la propia acción
     * @throws ValidationException con todos los errores de campo a la vez
     */
    public static Request create(RequestID id, UUID company, Action action, Target target,
            Optional<RawJson> payload, Optional<String> reason, UUID by, Optional<String> group) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(group, "group");
        Optional<String> effectiveGroup = group.filter(g -> !g.isEmpty());
        Validation v = new Validation();
        v.require(effectiveGroup.isEmpty() || Action.validSegment(effectiveGroup.get()), "group", "invalid",
                "group must match [a-z][a-z0-9_]*");
        v.require(!target.type().contains(":"), "target", "invalid", "target type cannot contain ':'");
        v.require(company != null && !company.isZero(), "company", "required", "company is required");
        try {
            Action.parse(action.value());
        } catch (ValidationException e) {
            v.add("action", "invalid", e.getMessage());
        }
        v.require(!GoText.trimSpace(target.type()).isEmpty() && !GoText.trimSpace(target.id()).isEmpty(), "target",
                "required", "target type and id are required");
        v.require(payload.isEmpty() || payload.get().isValid(), "payload", "invalid", "payload must be valid JSON");
        v.require(by != null && !by.isZero(), "requestedBy", "required", "requester is required");
        v.throwIfInvalid();

        String trimmed = GoText.trimSpace(reason.orElse(""));
        Optional<String> cleanReason = trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed);
        State state = new State(company, action, target, payload, cleanReason, by, DomainClock.now(), Status.PENDING,
                Optional.empty(), Optional.empty(), Optional.empty(), effectiveGroup);
        Request r = new Request(id, state);
        r.raise(new Requested(r.newEventMeta(), company, action, target, payload, cleanReason, by));
        return r;
    }

    /**
     * Rehace una solicitud persistida sin validar ni levantar eventos (la versión la fija el
     * repositorio).
     */
    public static Request reconstitute(RequestID id, State state) {
        return new Request(id, Objects.requireNonNull(state, "state"));
    }

    /** La clave de unicidad de una solicitud pendiente: {@code grupo:tipo:id} del objetivo. */
    public static String pendingKeyFor(String group, Target target) {
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(target, "target");
        return group + ":" + target.type() + ":" + target.id();
    }

    /**
     * La clave de unicidad de la solicitud: {@link #pendingKeyFor} mientras está pendiente y su
     * propio id después, que no choca con nada.
     */
    public String pendingKey() {
        if (s.status() != Status.PENDING) {
            return id().toString();
        }
        return pendingKeyFor(group(), s.target());
    }

    /** El grupo de la solicitud (la acción si no se dio otro). */
    public String group() {
        return s.group().filter(g -> !g.isEmpty()).orElse(s.action().value());
    }

    /** La foto de la solicitud. */
    public State state() {
        return s;
    }

    /** El estado. */
    public Status status() {
        return s.status();
    }

    /** La acción pedida. */
    public Action action() {
        return s.action();
    }

    /** La empresa. */
    public UUID company() {
        return s.company();
    }

    /** El solicitante. */
    public UUID requestedBy() {
        return s.requestedBy();
    }

    /**
     * Aprueba la solicitud. Quien la pidió no puede aprobarla.
     *
     * @throws RuleViolationException si ya está resuelta o la aprueba el solicitante
     * @throws ValidationException si {@code by} falta
     */
    public void approve(UUID by, String comment) {
        Objects.requireNonNull(comment, "comment");
        if (s.requestedBy().equals(by) && !s.status().isFinal()) {
            throw new RuleViolationException(CODE_SELF_RESOLUTION, "the requester cannot approve their own request");
        }
        resolve(by, comment, Status.APPROVED);
        raise(new Approved(newEventMeta(), s.company(), s.action(), s.target(), s.payload(), s.requestedBy(), by,
                s.comment()));
    }

    /**
     * Rechaza la solicitud con un comentario obligatorio. Quien la pidió no puede rechazarla.
     *
     * @throws RuleViolationException si ya está resuelta, la rechaza el solicitante o falta el comentario
     * @throws ValidationException si {@code by} falta
     */
    public void reject(UUID by, String comment) {
        Objects.requireNonNull(comment, "comment");
        if (!s.status().isFinal()) {
            if (s.requestedBy().equals(by)) {
                throw new RuleViolationException(CODE_SELF_RESOLUTION,
                        "the requester cannot reject their own request");
            }
            if (GoText.trimSpace(comment).isEmpty()) {
                throw new RuleViolationException(CODE_COMMENT_REQUIRED, "a rejection needs a comment");
            }
        }
        resolve(by, comment, Status.REJECTED);
        raise(new Rejected(newEventMeta(), s.company(), s.action(), s.target(), s.payload(), s.requestedBy(), by,
                s.comment()));
    }

    /**
     * Retira la solicitud. Sólo la cancela quien la pidió.
     *
     * @throws RuleViolationException si ya está resuelta o no la cancela el solicitante
     * @throws ValidationException si {@code by} falta
     */
    public void cancel(UUID by, String comment) {
        Objects.requireNonNull(comment, "comment");
        if (!s.status().isFinal() && !s.requestedBy().equals(by)) {
            throw new RuleViolationException(CODE_NOT_REQUESTER, "only the requester can cancel the request");
        }
        resolve(by, comment, Status.CANCELLED);
        raise(new Cancelled(newEventMeta(), s.company(), s.action(), s.target(), s.payload(), s.requestedBy(), by,
                s.comment()));
    }

    private void resolve(UUID by, String comment, Status to) {
        if (s.status().isFinal()) {
            throw new RuleViolationException(CODE_ALREADY_RESOLVED,
                    "approval request is already " + s.status().text());
        }
        if (by == null || by.isZero()) {
            throw new ValidationException(List.of(new FieldError("by", "required", "resolver is required")));
        }
        String trimmed = GoText.trimSpace(comment);
        s = new State(s.company(), s.action(), s.target(), s.payload(), s.reason(), s.requestedBy(), s.requestedAt(),
                to, Optional.of(by), Optional.of(DomainClock.now()),
                trimmed.isEmpty() ? Optional.empty() : Optional.of(trimmed), s.group());
    }

}
