package io.github.jhermoso.karpo.fw.application.hosting;

/** Un módulo falló al arrancar o al parar. La causa es el fallo del módulo. */
public final class ModuleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String module;

    ModuleException(String verb, String module, RuntimeException cause) {
        super(verb + " module \"" + module + "\": " + cause.getMessage(), cause);
        this.module = module;
    }

    /** El nombre del módulo que falló. */
    public String module() {
        return module;
    }
}
