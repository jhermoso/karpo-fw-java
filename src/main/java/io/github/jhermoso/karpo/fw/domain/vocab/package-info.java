/**
 * El lenguaje ubicuo común de Karpo: objetos de valor que todo contexto delimitado puede compartir
 * (nombres, datos de contacto, documentos de identificación, fechas y periodos, dinero...).
 *
 * <p>Convenciones comunes: las fábricas y los constructores validan y normalizan, y lanzan una
 * {@code ValidationException} con un error de campo por problema; los valores son inmutables; la
 * ausencia es {@code Optional.empty()}, no una instancia vacía.
 */
package io.github.jhermoso.karpo.fw.domain.vocab;
