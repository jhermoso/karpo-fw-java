package io.github.jhermoso.karpo.fw.application.authorization;

import io.github.jhermoso.karpo.fw.application.authz.Directory;
import io.github.jhermoso.karpo.fw.application.authz.Subject;
import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Un directorio en memoria, para pruebas y arranques sin base de datos.
 *
 * <p><strong>Concurrencia:</strong> seguro entre hilos; un cerrojo de lectura y escritura protege
 * los sujetos y el fallo simulado.
 */
public final class MemoryDirectory implements Directory {

    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<UUID, Subject> subjects = new HashMap<>();
    private RuntimeException failure;

    public MemoryDirectory() {
    }

    public void put(UUID id, Subject subject) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(subject, "subject");
        lock.writeLock().lock();
        try {
            subjects.put(id, subject);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Desde ahora toda consulta lanza {@code failure}, hasta {@link #recover()}. */
    public void failWith(RuntimeException failure) {
        setFailure(Objects.requireNonNull(failure, "failure"));
    }

    /** Deja de fallar. */
    public void recover() {
        setFailure(null);
    }

    private void setFailure(RuntimeException failure) {
        lock.writeLock().lock();
        try {
            this.failure = failure;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Optional<Subject> subject(Context ctx, UUID id) {
        lock.readLock().lock();
        try {
            if (failure != null) {
                throw failure;
            }
            return Optional.ofNullable(subjects.get(id));
        } finally {
            lock.readLock().unlock();
        }
    }
}
