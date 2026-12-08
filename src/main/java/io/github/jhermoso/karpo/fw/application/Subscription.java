package io.github.jhermoso.karpo.fw.application;

/** Una suscripción que se puede dar de baja; la baja es idempotente. */
@FunctionalInterface
public interface Subscription {

    void unsubscribe();
}
