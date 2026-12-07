/**
 * Los rasgos transversales componibles de los agregados de Karpo.
 *
 * <p>En lugar de una clase base que impone ocho interfaces a cada entidad, un agregado guarda en un
 * campo sólo los componentes que necesita ({@link io.github.jhermoso.karpo.fw.domain.traits.Activation},
 * {@link io.github.jhermoso.karpo.fw.domain.traits.Validity},
 * {@link io.github.jhermoso.karpo.fw.domain.traits.Audited},
 * {@link io.github.jhermoso.karpo.fw.domain.traits.TestFlag}) y delega en ellos los métodos de la
 * interfaz de lectura correspondiente.
 *
 * <p>Cada rasgo es estado más comportamiento sin efectos laterales ocultos: nunca lanza eventos ni
 * lee el contexto ambiente. El agregado decide qué evento de dominio lanzar cuando un método de un
 * rasgo informa de un cambio, y la capa de aplicación sella los datos de auditoría a partir del
 * contexto de la petición.
 */
package io.github.jhermoso.karpo.fw.domain.traits;
