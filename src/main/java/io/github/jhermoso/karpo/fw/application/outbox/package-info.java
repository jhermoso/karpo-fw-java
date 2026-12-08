/**
 * El outbox transaccional sobre {@link io.github.jhermoso.karpo.fw.application.OutboxStore}:
 * {@link io.github.jhermoso.karpo.fw.application.outbox.Recorder} codifica los eventos en la unidad
 * de trabajo del agregado y {@link io.github.jhermoso.karpo.fw.application.outbox.Relay} los entrega
 * (al menos una vez).
 */
package io.github.jhermoso.karpo.fw.application.outbox;
