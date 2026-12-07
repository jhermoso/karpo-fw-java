package io.github.jhermoso.karpo.fw.domain.traits;

/**
 * Lo implementan los agregados que se pueden marcar como datos de prueba: registros creados para
 * demostraciones o comprobaciones en entornos reales, que los informes excluyen.
 */
public interface TestMarked {

    /** Dice si el agregado son datos de prueba. */
    boolean isTest();
}
