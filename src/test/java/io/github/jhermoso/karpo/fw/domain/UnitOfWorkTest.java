package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Account;
import io.github.jhermoso.karpo.fw.domain.Fixtures.PartyId;
import io.github.jhermoso.karpo.fw.domain.spec.Order;
import io.github.jhermoso.karpo.fw.domain.spec.Spec;
import io.github.jhermoso.karpo.fw.domain.spec.Specification;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UnitOfWorkTest {

    private static final Context.Key<String> TX = Context.Key.of("tx");

    @Test
    void unitOfWorkAsALambda() {
        // UnitOfWorkFunc de Go desaparece: una lambda ya es la interfaz.
        UnitOfWork uow = (ctx, work) -> work.accept(ctx.with(TX, "tx-1"));
        List<Optional<String>> seen = new ArrayList<>();
        uow.run(Context.root(), ctx -> seen.add(ctx.get(TX)));
        assertEquals(List.of(Optional.of("tx-1")), seen);
    }

    /** Un repositorio mínimo para ejercitar las firmas del contrato: el contexto va siempre delante. */
    static final class OneAccountRepository implements Repository<PartyId, Account> {

        final List<String> calls = new ArrayList<>();
        final Account only;

        OneAccountRepository(Account only) {
            this.only = only;
        }

        @Override
        public Account get(Context ctx, PartyId id) {
            if (!only.id().equals(id)) {
                throw new NotFoundException(only.aggregateType(), id);
            }
            return only;
        }

        @Override
        public List<Account> find(Context ctx, Specification<Account> spec, List<Order<Account>> order) {
            calls.add("find order=" + order.size());
            return spec.isSatisfiedBy(only) ? List.of(only) : List.of();
        }

        @Override
        public Page<Account> findPage(Context ctx, Specification<Account> spec, PageRequest<Account> page) {
            List<Account> found = find(ctx, spec, page.sort());
            return Page.of(found, found.size(), page.number(), page.size());
        }

        @Override
        public long count(Context ctx, Specification<Account> spec) {
            return find(ctx, spec).size();
        }

        @Override
        public boolean exists(Context ctx, Specification<Account> spec) {
            return count(ctx, spec) > 0;
        }

        @Override
        public void save(Context ctx, Account agg) {
            AggregateRoot.markPersisted(agg, agg.version() + 1);
        }

        @Override
        public void delete(Context ctx, Account agg) {
            calls.add("delete");
        }
    }

    @Test
    void repositoryContractTakesTheContextFirst() {
        PartyId id = new PartyId(UUID.generate());
        Account acc = new Account(id);
        OneAccountRepository repo = new OneAccountRepository(acc);
        Context ctx = Context.root();

        assertSame(acc, repo.get(ctx, id));
        PartyId other = new PartyId(UUID.generate());
        NotFoundException e = org.junit.jupiter.api.Assertions.assertThrows(NotFoundException.class, () -> repo.get(ctx, other));
        assertEquals(Optional.of(other.toString()), e.id());

        // El variádico vacío de Go: find(ctx, spec) ordena sólo por identidad.
        assertEquals(List.of(acc), repo.find(ctx, Spec.all()));
        assertEquals(List.of("find order=0"), repo.calls);
        assertEquals(List.of(), repo.find(ctx, Spec.none()));
        assertEquals(1, repo.count(ctx, Spec.all()));
        assertEquals(true, repo.exists(ctx, Spec.all()));
        assertEquals(1, repo.findPage(ctx, Spec.all(), PageRequest.of(1, 10)).total());

        repo.save(ctx, acc);
        assertEquals(1, acc.version());
        repo.delete(ctx, acc);
    }
}
