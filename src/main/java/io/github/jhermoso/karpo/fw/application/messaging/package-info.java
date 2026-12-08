/**
 * Los eventos de integración: {@link io.github.jhermoso.karpo.fw.application.messaging.Recorder}
 * traduce y registra en el outbox de integración, {@link io.github.jhermoso.karpo.fw.application.messaging.Messaging#relay}
 * lo reenvía a un transporte y {@link io.github.jhermoso.karpo.fw.application.messaging.Consumer}
 * consume con inbox, de modo que una reentrega no tiene efecto.
 */
package io.github.jhermoso.karpo.fw.application.messaging;
