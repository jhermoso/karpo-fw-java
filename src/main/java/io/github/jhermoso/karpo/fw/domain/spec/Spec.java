package io.github.jhermoso.karpo.fw.domain.spec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Especificación inmutable sobre candidatos de tipo {@code T}: un árbol de expresiones y su
 * evaluación en memoria, construidos juntos.
 *
 * <p>Se compone a partir de campos tipados declarados junto al agregado (véase {@link Fields}):
 *
 * <pre>{@code
 * static final TextField<Party> NAME = Fields.text("legal_name", Party::legalName);
 * static final Field<Party, Boolean> ACTIVE = Fields.comparable("is_active", Party::isActive);
 *
 * Spec<Party> active = ACTIVE.eq(true).and(NAME.startsWith("Acme"));
 * }</pre>
 */
public final class Spec<T> implements Specification<T> {

    private final Expr expr;
    private final Predicate<T> eval;

    Spec(Expr expr, Predicate<T> eval) {
        this.expr = Objects.requireNonNull(expr, "expr");
        this.eval = Objects.requireNonNull(eval, "eval");
    }

    /**
     * Construye una especificación a partir de una expresión y su evaluación en memoria. Son
     * preferibles los campos tipados; éste es el punto de extensión para casos raros.
     */
    public static <T> Spec<T> of(Expr expr, Predicate<T> eval) {
        return new Spec<>(expr, eval);
    }

    /** Selecciona todos los candidatos. */
    public static <T> Spec<T> all() {
        return new Spec<>(new Const(true), c -> true);
    }

    /** No selecciona ningún candidato. */
    public static <T> Spec<T> none() {
        return new Spec<>(new Const(false), c -> false);
    }

    /** Convierte cualquier {@link Specification} en una {@code Spec}. */
    public static <T> Spec<T> from(Specification<T> s) {
        Objects.requireNonNull(s, "s");
        if (s instanceof Spec<T> spec) {
            return spec;
        }
        return new Spec<>(s.expr(), s::isSatisfiedBy);
    }

    /**
     * Declara una regla de negocio con nombre. {@code eval} es su semántica en memoria; cada
     * adaptador de persistencia que deba admitir la regla registra una traducción para
     * {@code name}. Los adaptadores sin traducción fallan con {@code UnsupportedException} en lugar
     * de cargar datos para filtrarlos en memoria.
     */
    public static <T> Spec<T> custom(String name, Predicate<T> eval, Object... args) {
        return new Spec<>(new CustomExpr(name, Arrays.asList(args)), eval);
    }

    /**
     * Combina especificaciones con un AND lógico. Los AND anidados se aplanan y las constantes
     * TRUE se descartan; una constante FALSE lo pliega todo a {@link #none()}.
     */
    @SafeVarargs
    public static <T> Spec<T> allOf(Specification<T>... specs) {
        List<Specification<T>> all = new ArrayList<>(specs.length);
        for (Specification<T> s : specs) {
            all.add(s);
        }
        return allOf(all);
    }

    /**
     * Combina especificaciones con un OR lógico. Los OR anidados se aplanan y las constantes FALSE
     * se descartan; una constante TRUE lo pliega todo a {@link #all()}.
     */
    @SafeVarargs
    public static <T> Spec<T> anyOf(Specification<T>... specs) {
        List<Specification<T>> all = new ArrayList<>(specs.length);
        for (Specification<T> s : specs) {
            all.add(s);
        }
        return anyOf(all);
    }

    /** Niega una especificación: pliega las constantes y cancela la doble negación. */
    public static <T> Spec<T> not(Specification<T> s) {
        Spec<T> inner = from(s);
        Predicate<T> eval = c -> !inner.isSatisfiedBy(c);
        return switch (inner.expr()) {
            case Const c -> c.value() ? none() : all();
            case NotExpr n -> new Spec<>(n.expr(), eval);
            default -> new Spec<>(new NotExpr(inner.expr()), eval);
        };
    }

    private static <T> Spec<T> allOf(List<Specification<T>> specs) {
        List<Spec<T>> parts = new ArrayList<>(specs.size());
        List<Expr> exprs = new ArrayList<>(specs.size());
        for (Specification<T> raw : specs) {
            Spec<T> s = from(raw);
            switch (s.expr()) {
                case Const c -> {
                    if (c.value()) {
                        continue;
                    }
                    return none();
                }
                case AndExpr and -> exprs.addAll(and.exprs());
                default -> exprs.add(s.expr());
            }
            parts.add(s);
        }
        if (parts.isEmpty()) {
            return all();
        }
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return new Spec<>(new AndExpr(exprs), c -> {
            for (Spec<T> p : parts) {
                if (!p.isSatisfiedBy(c)) {
                    return false;
                }
            }
            return true;
        });
    }

    private static <T> Spec<T> anyOf(List<Specification<T>> specs) {
        List<Spec<T>> parts = new ArrayList<>(specs.size());
        List<Expr> exprs = new ArrayList<>(specs.size());
        for (Specification<T> raw : specs) {
            Spec<T> s = from(raw);
            switch (s.expr()) {
                case Const c -> {
                    if (!c.value()) {
                        continue;
                    }
                    return all();
                }
                case OrExpr or -> exprs.addAll(or.exprs());
                default -> exprs.add(s.expr());
            }
            parts.add(s);
        }
        if (parts.isEmpty()) {
            return none();
        }
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return new Spec<>(new OrExpr(exprs), c -> {
            for (Spec<T> p : parts) {
                if (p.isSatisfiedBy(c)) {
                    return true;
                }
            }
            return false;
        });
    }

    @Override
    public boolean isSatisfiedBy(T candidate) {
        return eval.test(candidate);
    }

    @Override
    public Expr expr() {
        return expr;
    }

    /** Devuelve una especificación que se cumple cuando se cumplen ésta y todas las demás. */
    @SafeVarargs
    public final Spec<T> and(Specification<T>... others) {
        List<Specification<T>> all = new ArrayList<>(others.length + 1);
        all.add(this);
        for (Specification<T> s : others) {
            all.add(s);
        }
        return allOf(all);
    }

    /** Devuelve una especificación que se cumple cuando se cumple ésta o cualquiera de las demás. */
    @SafeVarargs
    public final Spec<T> or(Specification<T>... others) {
        List<Specification<T>> all = new ArrayList<>(others.length + 1);
        all.add(this);
        for (Specification<T> s : others) {
            all.add(s);
        }
        return anyOf(all);
    }

    /** Devuelve la negación de esta especificación. */
    public Spec<T> not() {
        return not(this);
    }
}
