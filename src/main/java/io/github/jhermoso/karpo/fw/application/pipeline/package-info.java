/**
 * Los intermediarios estándar de los casos de uso: validación, transacción, reintento por
 * concurrencia optimista, registro, telemetría, autorización e idempotencia. Se componen con
 * {@link io.github.jhermoso.karpo.fw.application.Handler#chain}; el primero es el más exterior.
 */
package io.github.jhermoso.karpo.fw.application.pipeline;
