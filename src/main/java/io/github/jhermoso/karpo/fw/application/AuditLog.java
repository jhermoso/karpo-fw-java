package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** El rastro de auditoría. Debe admitir llamadas desde varios hilos. */
public interface AuditLog {

    void append(Context ctx, List<AuditRecord> records);

    /** Los apuntes de un agregado, del más antiguo al más nuevo. */
    List<AuditRecord> trail(Context ctx, String aggregateType, String aggregateId);
}
