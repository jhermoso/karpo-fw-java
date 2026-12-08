package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.application.authz.ActorKind;
import io.github.jhermoso.karpo.fw.application.authz.AuthorizationContext;
import io.github.jhermoso.karpo.fw.application.authz.Authz;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;

/** Lo que la capa de aplicación lleva en el {@link Context}: canal, importación, actor, correlación y causalidad. */
public final class Contexts {

    private static final Context.Key<String> CORRELATION = Context.Key.of("application.correlationId");
    private static final Context.Key<String> CAUSATION = Context.Key.of("application.causationId");
    private static final Context.Key<Actor> ACTOR = Context.Key.of("application.actor");
    private static final Context.Key<Channel> CHANNEL = Context.Key.of("application.channel");
    private static final Context.Key<ImportProvenance> IMPORT = Context.Key.of("application.import");

    private Contexts() {
    }

    /** Apunta el canal; el texto se recorta y pasa a minúsculas, y uno desconocido se ignora. */
    public static Context withChannel(Context ctx, String raw) {
        String text = GoText.toLower(GoText.trimSpace(raw));
        for (Channel c : Channel.values()) {
            if (c.text().equals(text)) {
                return ctx.with(CHANNEL, c);
            }
        }
        return ctx;
    }

    public static Optional<Channel> channel(Context ctx) {
        return ctx.get(CHANNEL);
    }

    /** Apunta la importación en curso; si no trae ejecución (id cero), se le genera una. */
    public static Context withImportProvenance(Context ctx, ImportProvenance p) {
        ImportProvenance stored = p.runId().isZero()
                ? new ImportProvenance(p.sourceKey(), UUID.generate(), p.sourceFile())
                : p;
        return ctx.with(IMPORT, stored);
    }

    public static Optional<ImportProvenance> importProvenance(Context ctx) {
        return ctx.get(IMPORT);
    }

    public static Context withActor(Context ctx, Actor actor) {
        return ctx.with(ACTOR, actor);
    }

    /**
     * Quién actúa: el actor puesto con {@link #withActor}; si no, el del contexto de autorización
     * cuando es una persona; si no, el sistema.
     */
    public static Actor actorFrom(Context ctx) {
        Optional<Actor> explicit = ctx.get(ACTOR);
        if (explicit.isPresent()) {
            return explicit.get();
        }
        Optional<AuthorizationContext> authz = Authz.fromContext(ctx);
        if (authz.isPresent() && authz.get().actorKind() != ActorKind.SERVICE
                && authz.get().actorKind() != ActorKind.SYSTEM) {
            return authz.get().actor();
        }
        return Actor.SYSTEM;
    }

    /** Apunta el id de correlación; vacío lo quita. */
    public static Context withCorrelationId(Context ctx, String id) {
        return put(ctx, CORRELATION, id);
    }

    public static Context withCorrelationId(Context ctx, Optional<String> id) {
        return put(ctx, CORRELATION, id.orElse(""));
    }

    public static Optional<String> correlationId(Context ctx) {
        return ctx.get(CORRELATION);
    }

    /** Apunta el id del hecho que causó esta operación; vacío lo quita. */
    public static Context withCausationId(Context ctx, String id) {
        return put(ctx, CAUSATION, id);
    }

    public static Context withCausationId(Context ctx, Optional<String> id) {
        return put(ctx, CAUSATION, id.orElse(""));
    }

    public static Optional<String> causationId(Context ctx) {
        return ctx.get(CAUSATION);
    }

    private static Context put(Context ctx, Context.Key<String> key, String id) {
        Objects.requireNonNull(id, "id");
        return id.isEmpty() ? ctx.without(key) : ctx.with(key, id);
    }
}
