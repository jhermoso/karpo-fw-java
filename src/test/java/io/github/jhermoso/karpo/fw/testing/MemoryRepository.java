package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.AggregateRoot;
import io.github.jhermoso.karpo.fw.domain.ConflictException;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.Identifier;
import io.github.jhermoso.karpo.fw.domain.NotFoundException;
import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.PageRequest;
import io.github.jhermoso.karpo.fw.domain.Repository;
import io.github.jhermoso.karpo.fw.domain.spec.Order;
import io.github.jhermoso.karpo.fw.domain.spec.Specification;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.UnaryOperator;

/**
 * Un repositorio en memoria con las mismas reglas de versión que uno real. Guarda y devuelve copias
 * (la función de copia la da quien lo crea), así que nadie comparte instancia con el almacén.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos.
 */
public final class MemoryRepository<ID extends Identifier, T extends AggregateRoot<ID>> implements Repository<ID, T> {

    private record Row<T>(T agg, long version) {
    }

    private final MemoryStore store;
    private final String kind;
    private final UnaryOperator<T> copy;
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<ID, Row<T>> rows = new HashMap<>();

    public MemoryRepository(MemoryStore store, String kind, UnaryOperator<T> copy) {
        this.store = store;
        this.kind = kind;
        this.copy = copy;
    }

    private T out(Row<T> row) {
        T c = copy.apply(row.agg());
        AggregateRoot.markPersisted(c, row.version());
        return c;
    }

    @Override
    public T get(Context ctx, ID id) {
        ctx.throwIfDone();
        lock.lock();
        try {
            Row<T> row = rows.get(id);
            if (row == null) {
                throw new NotFoundException(kind, id);
            }
            return out(row);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void save(Context ctx, T agg) {
        ctx.throwIfDone();
        ID id = agg.id();
        long v = agg.version();
        Row<T> prev;
        lock.lock();
        try {
            prev = rows.get(id);
            if (v == 0 && prev != null) {
                throw new ConflictException(kind, id, v, "identity already exists");
            }
            if (v != 0 && prev == null) {
                throw new ConflictException(kind, id, v, "aggregate no longer exists");
            }
            if (v != 0 && prev.version() != v) {
                throw new ConflictException(kind, id, v, "stale version");
            }
            AggregateRoot.markPersisted(agg, v + 1);
            T stored = copy.apply(agg);
            stored.clearEvents(); // los eventos pendientes son de la instancia de quien llama
            rows.put(id, new Row<>(stored, v + 1));
        } finally {
            lock.unlock();
        }
        store.onRollback(ctx, () -> {
            lock.lock();
            try {
                if (prev != null) {
                    rows.put(id, prev);
                } else {
                    rows.remove(id);
                }
            } finally {
                lock.unlock();
            }
            AggregateRoot.markPersisted(agg, v);
        });
    }

    @Override
    public void delete(Context ctx, T agg) {
        ctx.throwIfDone();
        ID id = agg.id();
        Row<T> prev;
        lock.lock();
        try {
            prev = rows.get(id);
            if (prev == null) {
                throw new NotFoundException(kind, id);
            }
            if (prev.version() != agg.version()) {
                throw new ConflictException(kind, id, agg.version(), "stale version");
            }
            rows.remove(id);
        } finally {
            lock.unlock();
        }
        store.onRollback(ctx, () -> {
            lock.lock();
            try {
                rows.put(id, prev);
            } finally {
                lock.unlock();
            }
        });
    }

    private List<T> matching(Specification<T> spec, List<Order<T>> order) {
        List<T> out = new ArrayList<>();
        lock.lock();
        try {
            for (Row<T> row : rows.values()) {
                if (spec == null || spec.isSatisfiedBy(row.agg())) {
                    out.add(out(row));
                }
            }
        } finally {
            lock.unlock();
        }
        out.sort((a, b) -> {
            int c = Order.compareAll(order, a, b);
            return c != 0 ? c : a.id().toString().compareTo(b.id().toString());
        });
        return out;
    }

    @Override
    public List<T> find(Context ctx, Specification<T> spec, List<Order<T>> order) {
        ctx.throwIfDone();
        return matching(spec, order);
    }

    @Override
    public Page<T> findPage(Context ctx, Specification<T> spec, PageRequest<T> page) {
        ctx.throwIfDone();
        List<T> all = matching(spec, page.sort());
        int start = (int) Math.min(page.offset(), all.size());
        int end = Math.min(start + page.size(), all.size());
        return Page.of(all.subList(start, end), all.size(), page.number(), page.size());
    }

    @Override
    public long count(Context ctx, Specification<T> spec) {
        ctx.throwIfDone();
        return matching(spec, List.of()).size();
    }

    @Override
    public boolean exists(Context ctx, Specification<T> spec) {
        return count(ctx, spec) > 0;
    }
}
