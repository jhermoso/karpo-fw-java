package io.github.jhermoso.karpo.fw.application.orchestration;

import io.github.jhermoso.karpo.fw.application.AuditLog;
import io.github.jhermoso.karpo.fw.application.AuditOperation;
import io.github.jhermoso.karpo.fw.application.AuditRecord;
import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.EventRecorder;
import io.github.jhermoso.karpo.fw.application.Publisher;
import io.github.jhermoso.karpo.fw.domain.AggregateRoot;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.Identifier;
import io.github.jhermoso.karpo.fw.domain.Repository;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UnitOfWork;
import io.github.jhermoso.karpo.fw.domain.traits.Auditable;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.traits.Snapshotter;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/**
 * Coordina el ciclo de vida de un agregado dentro de una unidad de trabajo: cargar, ejecutar el
 * comportamiento, guardar con concurrencia optimista y registrar eventos (outbox) y rastro de
 * auditoría; tras confirmar, publica en proceso.
 *
 * <p><strong>Concurrencia:</strong> sin estado mutable propio, pero cada agregado cargado queda
 * confinado al hilo que ejecuta la operación; la concurrencia entre operaciones la resuelve la
 * versión del agregado.
 */
public final class Orchestrator<ID extends Identifier, T extends AggregateRoot<ID>> {

    /**
     * @param outbox registra los eventos en la misma unidad de trabajo que el estado
     * @param publisher publica los eventos en proceso tras confirmar
     * @param auditLog añade un apunte de auditoría por alta, modificación y baja
     */
    public record Options(Optional<EventRecorder> outbox, Optional<Publisher> publisher,
            Optional<AuditLog> auditLog) {

        public static final Options DEFAULTS = new Options(Optional.empty(), Optional.empty(), Optional.empty());

        public Options {
            Objects.requireNonNull(outbox, "outbox");
            Objects.requireNonNull(publisher, "publisher");
            Objects.requireNonNull(auditLog, "auditLog");
        }

        public Options withOutbox(EventRecorder r) {
            return new Options(Optional.of(r), publisher, auditLog);
        }

        public Options withPublisher(Publisher p) {
            return new Options(outbox, Optional.of(p), auditLog);
        }

        public Options withAuditLog(AuditLog l) {
            return new Options(outbox, publisher, Optional.of(l));
        }
    }

    private final Repository<ID, T> repo;
    private final UnitOfWork uow;
    private final Options options;

    private Orchestrator(Repository<ID, T> repo, UnitOfWork uow, Options options) {
        this.repo = Objects.requireNonNull(repo, "repo");
        this.uow = Objects.requireNonNull(uow, "uow");
        this.options = Objects.requireNonNull(options, "options");
    }

    public static <ID extends Identifier, T extends AggregateRoot<ID>> Orchestrator<ID, T> of(
            Repository<ID, T> repo, UnitOfWork uow, Options options) {
        return new Orchestrator<>(repo, uow, options);
    }

    /** El repositorio, para consultas. */
    public Repository<ID, T> repository() {
        return repo;
    }

    /** Guarda un agregado nuevo y registra sus eventos; si es {@link Auditable}, lo sella antes. */
    public void create(Context ctx, T agg) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(agg, "agg");
        List<List<Event>> evts = new ArrayList<>(1);
        uow.run(ctx, c -> evts.add(commit(c, agg, AuditOperation.CREATED, Optional.empty())));
        afterCommit(ctx, agg, evts.getFirst());
    }

    /** Carga el agregado, le aplica {@code fn} y lo guarda; devuelve el agregado actualizado. */
    public T update(Context ctx, ID id, BiConsumer<Context, T> fn) {
        Objects.requireNonNull(fn, "fn");
        return execute(ctx, id, (c, agg) -> {
            fn.accept(c, agg);
            return agg;
        });
    }

    /** Carga el agregado y lo borra. */
    public void delete(Context ctx, ID id) {
        delete(ctx, id, (c, agg) -> {
        });
    }

    /** Carga el agregado, deja que {@code fn} compruebe reglas y lance eventos, y lo borra. */
    public void delete(Context ctx, ID id, BiConsumer<Context, T> fn) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fn, "fn");
        List<T> agg = new ArrayList<>(1);
        List<List<Event>> evts = new ArrayList<>(1);
        uow.run(ctx, c -> {
            T loaded = repo.get(c, id);
            Optional<Map<String, Object>> before = snapshot(loaded);
            fn.accept(c, loaded);
            agg.add(loaded);
            evts.add(commit(c, loaded, AuditOperation.DELETED, before));
        });
        afterCommit(ctx, agg.getFirst(), evts.getFirst());
    }

    /**
     * Carga el agregado, ejecuta {@code fn} (el comportamiento) y lo guarda, todo en una unidad de
     * trabajo; devuelve el resultado de {@code fn}.
     */
    public <R> R execute(Context ctx, ID id, BiFunction<Context, T, R> fn) {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fn, "fn");
        List<R> result = new ArrayList<>(1);
        List<T> agg = new ArrayList<>(1);
        List<List<Event>> evts = new ArrayList<>(1);
        uow.run(ctx, c -> {
            T loaded = repo.get(c, id);
            Optional<Map<String, Object>> before = snapshot(loaded);
            result.add(fn.apply(c, loaded));
            agg.add(loaded);
            evts.add(commit(c, loaded, AuditOperation.UPDATED, before));
        });
        afterCommit(ctx, agg.getFirst(), evts.getFirst());
        return result.getFirst();
    }

    private List<Event> commit(Context ctx, T agg, AuditOperation op, Optional<Map<String, Object>> before) {
        List<Event> evts = List.copyOf(agg.pendingEvents());
        Actor actor = Contexts.actorFrom(ctx);
        Instant now = DomainClock.now();
        if (op == AuditOperation.DELETED) {
            repo.delete(ctx, agg);
        } else {
            if (agg instanceof Auditable a) {
                Auditable.stamp(a, actor, now);
            }
            repo.save(ctx, agg);
        }
        if (!evts.isEmpty() && options.outbox().isPresent()) {
            options.outbox().get().record(ctx, evts);
        }
        if (options.auditLog().isPresent()) {
            options.auditLog().get().append(ctx, List.of(auditRecord(ctx, agg, op, actor, now, before, evts)));
        }
        return evts;
    }

    private static Optional<Map<String, Object>> snapshot(Object agg) {
        return agg instanceof Snapshotter s ? Optional.of(s.auditSnapshot()) : Optional.empty();
    }

    private AuditRecord auditRecord(Context ctx, T agg, AuditOperation op, Actor actor, Instant at,
            Optional<Map<String, Object>> before, List<Event> evts) {
        Optional<Map<String, Object>> after = op == AuditOperation.DELETED ? Optional.empty() : snapshot(agg);
        List<FieldChange> changes = before.isPresent() || after.isPresent()
                ? FieldChange.diff(before.orElse(Map.of()), after.orElse(Map.of()))
                : List.of();
        return new AuditRecord(UUID.generate().toString(), agg.aggregateType(), agg.id().toString(), agg.version(),
                op, actor, Contexts.channel(ctx), Contexts.importProvenance(ctx), Contexts.correlationId(ctx), at,
                changes, evts.stream().map(Event::eventType).toList());
    }

    private void afterCommit(Context ctx, T agg, List<Event> evts) {
        agg.clearEvents();
        if (options.publisher().isEmpty() || evts.isEmpty()) {
            return;
        }
        Publisher publisher = options.publisher().get();
        List<RuntimeException> errors = new ArrayList<>();
        for (Event evt : evts) {
            try {
                publisher.publish(ctx, evt);
            } catch (RuntimeException e) {
                errors.add(e);
            }
        }
        if (!errors.isEmpty()) {
            RuntimeException first = errors.getFirst();
            EventsNotPublishedException ex = new EventsNotPublishedException(first);
            errors.stream().skip(1).forEach(ex::addSuppressed);
            throw ex;
        }
    }
}
