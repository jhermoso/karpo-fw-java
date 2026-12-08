package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** Lleva el esquema de la base de datos al que declara el código. */
public interface SchemaMigrator {

    List<MigrationStatus> status(Context ctx);

    /** Aplica lo pendiente y devuelve el estado final. */
    List<MigrationStatus> migrate(Context ctx);

    /** @throws SchemaOutdatedException o {@link SchemaDirtyException} si el esquema no está al día */
    void verify(Context ctx);
}
