package io.github.jhermoso.karpo.fw.domain.spec;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Campo de cadena ordenado con operadores de patrón. Ordena por punto de código, como Go, no por
 * unidades UTF-16.
 */
public final class TextField<T> extends OrderedField<T, String> {

    TextField(String name, Function<T, String> get) {
        super(name, get, GoText::compareCodePoints);
    }

    private Spec<T> textSpec(Op op, String v, Predicate<String> ok) {
        return new Spec<>(Compare.of(name, op, v), c -> ok.test(get.apply(c)));
    }

    /** Selecciona los valores que contienen {@code sub} (las mayúsculas siguen la intercalación del almacén). */
    public Spec<T> contains(String sub) {
        return textSpec(Op.CONTAINS, sub, s -> s.contains(sub));
    }

    /** Selecciona los valores que empiezan por {@code prefix}. */
    public Spec<T> startsWith(String prefix) {
        return textSpec(Op.STARTS_WITH, prefix, s -> s.startsWith(prefix));
    }

    /** Selecciona los valores que terminan en {@code suffix}. */
    public Spec<T> endsWith(String suffix) {
        return textSpec(Op.ENDS_WITH, suffix, s -> s.endsWith(suffix));
    }

    /** Selecciona los valores iguales a {@code v} sin distinguir mayúsculas, en todos los almacenes. */
    public Spec<T> equalFold(String v) {
        return textSpec(Op.EQUAL_FOLD, v, s -> GoText.equalFold(s, v));
    }

    /** Selecciona los valores que contienen {@code sub} sin distinguir mayúsculas, en todos los almacenes. */
    public Spec<T> containsFold(String sub) {
        String lower = GoText.toLower(sub);
        return textSpec(Op.CONTAINS_FOLD, sub, s -> GoText.toLower(s).contains(lower));
    }
}
