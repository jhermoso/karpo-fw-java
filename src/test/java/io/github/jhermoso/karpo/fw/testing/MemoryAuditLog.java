package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.application.AuditLog;
import io.github.jhermoso.karpo.fw.application.AuditRecord;
import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.ArrayList;
import java.util.List;

/** Un registro de auditoría en memoria. Seguro entre hilos; lo añadido en una unidad que falla se deshace. */
public final class MemoryAuditLog implements AuditLog {

    private final MemoryStore store;
    private final List<AuditRecord> records = new ArrayList<>();

    public MemoryAuditLog(MemoryStore store) {
        this.store = store;
    }

    @Override
    public void append(Context ctx, List<AuditRecord> added) {
        List<AuditRecord> copy = List.copyOf(added);
        synchronized (records) {
            records.addAll(copy);
        }
        store.onRollback(ctx, () -> {
            synchronized (records) {
                copy.forEach(records::remove);
            }
        });
    }

    @Override
    public List<AuditRecord> trail(Context ctx, String aggregateType, String aggregateId) {
        synchronized (records) {
            return records.stream()
                    .filter(r -> r.aggregateType().equals(aggregateType) && r.aggregateId().equals(aggregateId))
                    .toList();
        }
    }
}
