package io.github.jhermoso.karpo.fw.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * El contexto de una operación: lo que en Go es {@code context.Context}. Es un objeto inmutable que
 * se pasa explícitamente, como <strong>primer parámetro</strong>, a toda operación que en Go lo
 * recibe. Nunca es estado ambiental.
 *
 * <p>Hoy sólo lleva valores (el actor de la petición, la transacción en curso...). La cancelación y
 * el plazo se añadirán como métodos nuevos.
 */
public final class Context {

    private static final Context ROOT = new Context(null, null, null);

    private final Context parent;
    private final Key<?> key;
    private final Object value;

    private Context(Context parent, Key<?> key, Object value) {
        this.parent = parent;
        this.key = key;
        this.value = value;
    }

    /** El contexto vacío del que derivan los demás ({@code context.Background()} de Go). */
    public static Context root() {
        return ROOT;
    }

    /** Devuelve un contexto hijo que además lleva {@code value} bajo {@code key}. Éste no cambia. */
    public <T> Context with(Key<T> key, T value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        return new Context(this, key, value);
    }

    /** El valor guardado bajo {@code key} en este contexto o en el antepasado más cercano que lo tenga. */
    public <T> Optional<T> get(Key<T> key) {
        Objects.requireNonNull(key, "key");
        for (Context c = this; c != ROOT; c = c.parent) {
            if (c.key == key) {
                @SuppressWarnings("unchecked") // with() sólo guarda un T bajo una Key<T>
                T found = (T) c.value;
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    /**
     * Clave de un valor del contexto. La igualdad es <strong>por identidad</strong>: dos claves con
     * el mismo nombre son distintas, como las claves privadas de Go, así que un paquete que guarda
     * su clave en un campo privado es el único que puede leer su valor.
     */
    public static final class Key<T> {

        private final String name;

        private Key(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        /** Crea una clave nueva. El nombre sólo sirve para las trazas. */
        public static <T> Key<T> of(String name) {
            return new Key<>(name);
        }

        /** El nombre de la clave. */
        public String name() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
