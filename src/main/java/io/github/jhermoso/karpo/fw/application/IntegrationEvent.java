package io.github.jhermoso.karpo.fw.application;

/** Un hecho que un contexto publica para los demás; su forma es un contrato entre contextos. */
public interface IntegrationEvent {

    String integrationEventType();
}
