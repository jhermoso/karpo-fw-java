package io.github.jhermoso.karpo.fw.application.orchestration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.jhermoso.karpo.fw.application.AuditOperation;
import io.github.jhermoso.karpo.fw.application.AuditRecord;
import io.github.jhermoso.karpo.fw.application.Channel;
import io.github.jhermoso.karpo.fw.application.Contexts;
import io.github.jhermoso.karpo.fw.application.ImportProvenance;
import io.github.jhermoso.karpo.fw.domain.AggregateRoot;
import io.github.jhermoso.karpo.fw.domain.BaseAggregateRoot;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.DomainClock;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;
import io.github.jhermoso.karpo.fw.domain.traits.Activation;
import io.github.jhermoso.karpo.fw.domain.traits.Auditable;
import io.github.jhermoso.karpo.fw.domain.traits.Audited;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.traits.Snapshotter;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.json.Json;
import io.github.jhermoso.karpo.fw.testing.MemoryAuditLog;
import io.github.jhermoso.karpo.fw.testing.MemoryRepository;
import io.github.jhermoso.karpo.fw.testing.MemoryStore;
import io.github.jhermoso.karpo.fw.time.fake.FakeClock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrchestratorAuditTest {

    static final class AccountId extends UuidIdentifier {
        AccountId(UUID value) {
            super(value);
        }
    }

    record AccountClosed(EventMeta meta) implements Event {
        static final String TYPE = "test.account_closed";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    /** Se compone de rasgos en vez de heredar de una entidad de negocio. */
    static final class Account extends BaseAggregateRoot<AccountId> implements Auditable, Snapshotter {
        private final Activation activation;
        private final Audited audited;
        private final Name name;
        Money limit;

        Account(AccountId id, Name name, Money limit, Activation activation, Audited audited) {
            super("test.account", id);
            this.name = name;
            this.limit = limit;
            this.activation = activation;
            this.audited = audited;
        }

        static Account create(String name, String limit) {
            return new Account(new AccountId(UUID.generate()), Name.of(name), Money.of(limit, "EUR"), new Activation(),
                    new Audited());
        }

        Account copy() {
            Account c = new Account(id(), name, limit, Activation.restored(activation.isActive()),
                    audited.auditStamp().map(Audited::restored).orElseGet(Audited::new));
            AggregateRoot.markPersisted(c, version());
            return c;
        }

        void close() {
            if (activation.deactivate()) {
                raise(new AccountClosed(newEventMeta()));
            }
        }

        @Override
        public Audited audited() {
            return audited;
        }

        @Override
        public Map<String, Object> auditSnapshot() {
            return Map.of("name", name.toString(), "limit", limit, "active", activation.isActive());
        }
    }

    private final MemoryStore store = new MemoryStore();
    private final MemoryAuditLog log = new MemoryAuditLog(store);
    private final Orchestrator<AccountId, Account> orch = Orchestrator.of(
            new MemoryRepository<>(store, "test.account", Account::copy), store,
            Orchestrator.Options.DEFAULTS.withAuditLog(log));

    @Test
    void auditTrail() {
        try (var _ = DomainClock.set(new FakeClock(Instant.parse("2026-09-27T09:00:00Z")))) {
            Actor ana = Actor.of(UUID.generate(), "Ana");
            Actor luis = Actor.of(UUID.generate(), "Luis");
            Context ctx = Contexts.withChannel(Contexts.withActor(Context.root(), ana), "WEB");
            Account acc = Account.create("Main", "1000");
            orch.create(ctx, acc);
            assertEquals(Optional.of(ana), acc.audited().createdBy());
            assertTrue(acc.audited().createdAt().isPresent());

            Context importCtx = Contexts.withImportProvenance(Contexts.withActor(Context.root(), luis),
                    new ImportProvenance("legacy-crm", UUID.NIL, Optional.of("accounts.csv")));
            Account updated = orch.update(importCtx, acc.id(), (c, a) -> {
                a.limit = Money.of("1500", "EUR");
                a.close();
            });
            assertEquals(Optional.of(luis), updated.audited().modifiedBy());
            assertEquals(Optional.of(ana), updated.audited().createdBy());

            List<AuditRecord> trail = log.trail(ctx, "test.account", acc.id().toString());
            assertEquals(2, trail.size());
            AuditRecord created = trail.get(0);
            AuditRecord changed = trail.get(1);
            assertEquals(AuditOperation.CREATED, created.operation());
            assertEquals(ana, created.actor());
            assertEquals(Optional.of(Channel.WEB), created.channel());
            assertEquals(1, created.aggregateVersion());
            assertEquals(3, created.changes().size());

            assertEquals(AuditOperation.UPDATED, changed.operation());
            assertEquals(luis, changed.actor());
            assertEquals(2, changed.aggregateVersion());
            assertEquals(List.of("active", "limit"), changed.changes().stream().map(FieldChange::field).toList());
            assertEquals(List.of(AccountClosed.TYPE), changed.events());
            assertEquals("legacy-crm", changed.importProvenance().orElseThrow().sourceKey());
            assertFalse(changed.importProvenance().orElseThrow().runId().isZero());

            // El apunte producido tiene forma JSON: se escribe y se vuelve a leer.
            AuditRecord back = Json.decode(Json.encode(changed), AuditRecord.class);
            assertEquals(changed.id(), back.id());
            assertEquals(changed.events(), back.events());

            orch.delete(ctx, acc.id());
            trail = log.trail(ctx, "test.account", acc.id().toString());
            AuditRecord last = trail.getLast();
            assertEquals(AuditOperation.DELETED, last.operation());
            assertEquals(3, last.changes().size());
            assertTrue(last.changes().getFirst().newValue().isEmpty());
        }
    }

    @Test
    void auditRolledBackWithTheCommand() {
        Account acc = Account.create("Main", "10");
        orch.create(Context.root(), acc);
        IllegalStateException boom = new IllegalStateException("boom");
        assertSame(boom, assertThrows(IllegalStateException.class, () -> orch.update(Context.root(), acc.id(), (c, a) -> {
            a.close();
            throw boom;
        })));
        List<AuditRecord> trail = log.trail(Context.root(), "test.account", acc.id().toString());
        assertEquals(1, trail.size());
        assertEquals(Actor.SYSTEM, Contexts.actorFrom(Context.root()));
        assertEquals(Actor.SYSTEM, trail.getFirst().actor());
    }
}
