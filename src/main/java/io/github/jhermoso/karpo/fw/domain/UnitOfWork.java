package io.github.jhermoso.karpo.fw.domain;

import java.util.function.Consumer;

/**
 * Define una frontera atómica. {@link #run} ejecuta {@code work} en una transacción ligada al
 * contexto que recibe {@code work}: toda llamada a repositorio hecha con ese contexto se une a
 * ella. La transacción se confirma cuando {@code work} vuelve y se deshace cuando lanza cualquier
 * {@code Throwable}. Las llamadas anidadas se unen a la unidad de trabajo exterior.
 */
@FunctionalInterface
public interface UnitOfWork {

    /** Ejecuta {@code work} dentro de la unidad de trabajo ({@code Do} de Go). */
    void run(Context ctx, Consumer<Context> work);
}
