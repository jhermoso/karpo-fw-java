package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.application.InboxStore;
import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Un inbox en memoria. Seguro entre hilos; una reclamación dentro de una unidad que falla se deshace. */
public final class MemoryInbox implements InboxStore {

    private final MemoryStore store;
    private final Set<List<String>> seen = new HashSet<>();

    public MemoryInbox(MemoryStore store) {
        this.store = store;
    }

    @Override
    public boolean claim(Context ctx, String consumer, String messageId) {
        List<String> key = List.of(consumer, messageId);
        synchronized (seen) {
            if (!seen.add(key)) {
                return false;
            }
        }
        store.onRollback(ctx, () -> {
            synchronized (seen) {
                seen.remove(key);
            }
        });
        return true;
    }
}
