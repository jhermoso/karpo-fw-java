package io.github.jhermoso.karpo.fw.application;

import java.util.List;

/** Un módulo de la aplicación: un contexto delimitado u otra pieza con ciclo de vida. */
public interface Module {

    String name();

    /** Los nombres de los módulos que deben arrancar antes. */
    List<String> dependencies();
}
