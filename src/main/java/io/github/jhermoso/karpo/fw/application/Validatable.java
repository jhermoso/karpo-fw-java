package io.github.jhermoso.karpo.fw.application;

/** Una petición que sabe validarse: lanza (lo normal, una ValidationException) si no es válida. */
@FunctionalInterface
public interface Validatable {

    void validate();
}
