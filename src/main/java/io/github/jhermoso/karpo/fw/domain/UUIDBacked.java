package io.github.jhermoso.karpo.fw.domain;

/**
 * Lo implementan los identificadores que se almacenan como UUID. Los adaptadores de persistencia lo
 * usan para convertir los identificadores tipados en valores de base de datos.
 */
public interface UUIDBacked {

    /** El UUID subyacente. */
    UUID baseUuid();
}
