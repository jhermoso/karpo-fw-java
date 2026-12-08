package io.github.jhermoso.karpo.fw.json;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.LongID;
import io.github.jhermoso.karpo.fw.domain.LongIdentifier;
import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UuidIdentifier;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.Approved;
import io.github.jhermoso.karpo.fw.domain.approval.Cancelled;
import io.github.jhermoso.karpo.fw.domain.approval.Rejected;
import io.github.jhermoso.karpo.fw.domain.approval.Requested;
import io.github.jhermoso.karpo.fw.domain.approval.Status;
import io.github.jhermoso.karpo.fw.domain.approval.Target;
import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.CurrencyCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Date;
import io.github.jhermoso.karpo.fw.domain.vocab.Decimals;
import io.github.jhermoso.karpo.fw.domain.vocab.Description;
import io.github.jhermoso.karpo.fw.domain.vocab.Email;
import io.github.jhermoso.karpo.fw.domain.vocab.IBAN;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.domain.vocab.Percentage;
import io.github.jhermoso.karpo.fw.domain.vocab.Phone;
import io.github.jhermoso.karpo.fw.domain.vocab.RegionCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Remark;
import io.github.jhermoso.karpo.fw.domain.vocab.Tag;
import io.github.jhermoso.karpo.fw.domain.vocab.URL;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;

/**
 * Decide si un tipo tiene forma JSON y, si la tiene, construye su regla (regla 12 de
 * docs/correspondencias.md, §1.4). Sólo usa reflexión del JDK y la presencia de las anotaciones de
 * Jackson; no conoce los paquetes de aplicación.
 *
 * <p><strong>Concurrencia:</strong> el veredicto de cada clase (su regla, o el motivo del rechazo)
 * se calcula una vez y se guarda en un {@link ClassValue}; las reglas son inmutables.
 */
final class Shapes {

    private static final String DOMAIN = "io.github.jhermoso.karpo.fw.domain";

    /** Paquetes de dominio cerrados: de ellos sólo tiene forma lo que está en una tabla. */
    private static final Set<String> CLOSED_PACKAGES =
            Set.of(DOMAIN, DOMAIN + ".vocab", DOMAIN + ".spec", DOMAIN + ".traits", DOMAIN + ".approval");

    /** Los {@code record} de dominio que salen como objeto con sus componentes (reglas 1 y 2). */
    private static final Set<Class<?>> DOMAIN_RECORDS =
            Set.of(EventMeta.class, Target.class, Requested.class, Approved.class, Rejected.class, Cancelled.class);

    /** Tipos con regla propia que no depende de genéricos. */
    private static final Map<Class<?>, Rule> SIMPLE = simpleRules();

    /** Por clase: su {@link Rule}, o un {@code String} con el motivo del rechazo. */
    private static volatile ClassValue<Object> verdicts = newVerdicts();

    private static ClassValue<Object> newVerdicts() {
        return new ClassValue<>() {
            @Override
            protected Object computeValue(Class<?> type) {
                try {
                    return new Build().ofClass(type);
                } catch (NoForm e) {
                    return e.describe(type);
                }
            }
        };
    }

    /**
     * Olvida los veredictos calculados. Sólo para las pruebas del paquete: las de mutación cambian
     * este código en caliente y un veredicto guardado taparía el cambio.
     */
    static void forget() {
        verdicts = newVerdicts();
    }

    private Shapes() {
    }

    /**
     * La regla de {@code type}.
     *
     * @throws JsonCodecException si el tipo no tiene forma JSON
     */
    static Rule ruleFor(Class<?> type) {
        Object verdict = verdicts.get(type);
        if (verdict instanceof Rule rule) {
            return rule;
        }
        throw new JsonCodecException((String) verdict);
    }

    /**
     * Escribe un valor por su clase en ejecución: listas, mapas y opcionales, elemento a elemento;
     * lo demás, con la regla de su clase.
     */
    static Node writeDynamic(Object value) {
        if (value == null) {
            throw new JsonCodecException("a null value has no JSON form");
        }
        if (value instanceof List<?> list) {
            List<Node> items = new ArrayList<>(list.size());
            for (Object item : list) {
                items.add(writeDynamic(item));
            }
            return new Node.Arr(items);
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Node> fields = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!(e.getKey() instanceof String key)) {
                    throw new JsonCodecException("a map with a key that is not a String has no JSON form");
                }
                fields.put(key, writeDynamic(e.getValue()));
            }
            return new Node.Obj(fields);
        }
        if (value instanceof Optional<?> optional) {
            return optional.isPresent() ? writeDynamic(optional.get()) : Node.Null.INSTANCE;
        }
        if (value instanceof Page<?>) {
            return Domain.DYNAMIC_PAGE.write(value); // cada elemento, por su clase en ejecución
        }
        return ruleFor(value.getClass()).write(value);
    }

    private static Map<Class<?>, Rule> simpleRules() {
        Map<Class<?>, Rule> rules = new HashMap<>();
        rules.put(String.class, Rules.STRING);
        rules.put(boolean.class, Rules.BOOL);
        rules.put(Boolean.class, Rules.BOOL);
        rules.put(int.class, Rules.INT);
        rules.put(Integer.class, Rules.INT);
        rules.put(long.class, Rules.LONG);
        rules.put(Long.class, Rules.LONG);
        rules.put(double.class, Rules.DOUBLE);
        rules.put(Double.class, Rules.DOUBLE);
        rules.put(BigDecimal.class, Rules.DECIMAL);
        rules.put(Instant.class, Rules.INSTANT);
        rules.put(OptionalLong.class, Rules.OPTIONAL_LONG);
        rules.put(RawJson.class, Rules.RAW);
        rules.put(UUID.class, Rules.UUID_RULE);
        rules.put(LongID.class, Rules.LONG_ID);
        // Regla 8: el texto que escribe MarshalText de Go y la fábrica desde String.
        text(rules, Name.class, Name::toString, Name::of);
        text(rules, Description.class, Description::toString, Description::of);
        text(rules, Remark.class, Remark::toString, Remark::of);
        text(rules, Tag.class, Tag::toString, Tag::of);
        text(rules, CountryCode.class, CountryCode::toString, CountryCode::of);
        text(rules, CurrencyCode.class, CurrencyCode::toString, CurrencyCode::of);
        text(rules, RegionCode.class, RegionCode::toString, RegionCode::of);
        text(rules, Email.class, Email::toString, Email::of);
        text(rules, Phone.class, Phone::toString, Phone::of);
        text(rules, URL.class, URL::toString, URL::of);
        text(rules, IBAN.class, IBAN::toString, IBAN::of);
        text(rules, Date.class, Date::toString, Date::parse);
        text(rules, Percentage.class, p -> Decimals.toPlain(p.points()), Percentage::of); // sin el «%»
        // Regla 9.
        text(rules, Action.class, Action::value, Action::new);
        text(rules, Status.class, Status::text, Status::parse);
        Domain.register(rules); // regla 14
        return Map.copyOf(rules);
    }

    private static <T> void text(Map<Class<?>, Rule> rules, Class<T> type, Function<T, String> toText,
            Function<String, T> fromText) {
        rules.put(type, new Rules.Text<>(type, toText, fromText));
    }

    /** El tipo no tiene forma JSON. Lleva el tipo rechazado y el camino de componentes hasta él. */
    static final class NoForm extends RuntimeException {

        private final String rejected;
        private final String detail;
        private String path = "";

        NoForm(Type rejected, String detail) {
            super(null, null, false, false);
            this.rejected = rejected.getTypeName();
            this.detail = detail;
        }

        NoForm under(String segment) {
            path = segment + path;
            return this;
        }

        String describe(Class<?> root) {
            StringBuilder b = new StringBuilder("type ").append(rejected).append(" has no JSON form");
            if (!detail.isEmpty()) {
                b.append(": ").append(detail);
            }
            if (!path.isEmpty()) {
                b.append(" (at ").append(root.getSimpleName()).append(path).append(')');
            }
            return b.toString();
        }
    }

    /**
     * La construcción de la regla de una clase raíz. Guarda las reglas de las clases ya vistas (o
     * en curso, para cortar los ciclos); si cualquier tipo alcanzable no tiene forma, la raíz
     * tampoco.
     */
    static final class Build {

        private final Map<Class<?>, Rule> seen = new HashMap<>();

        Rule of(Type type) {
            if (type instanceof Class<?> c) {
                return ofClass(c);
            }
            if (type instanceof ParameterizedType p && p.getRawType() instanceof Class<?> raw) {
                Type[] args = p.getActualTypeArguments();
                if (raw == Optional.class) {
                    return new Rules.OptionalOf(of(args[0]));
                }
                if (raw == List.class) {
                    return new Rules.ListOf(under("[]", args[0]));
                }
                if (raw == Map.class) {
                    if (args[0] != String.class) {
                        throw new NoForm(type, "a map key must be a String");
                    }
                    return new Rules.MapOf(under("{}", args[1]));
                }
                if (raw == Page.class) {
                    return Domain.page(under(".items[]", args[0]));
                }
            }
            throw new NoForm(type, ""); // variable de tipo, comodín, array genérico u otro tipo genérico
        }

        Rule under(String segment, Type type) {
            try {
                return of(type);
            } catch (NoForm e) {
                throw e.under(segment);
            }
        }

        Rule ofClass(Class<?> c) {
            Rule simple = SIMPLE.get(c);
            if (simple != null) {
                return simple;
            }
            Rule known = seen.get(c);
            if (known != null) {
                return known;
            }
            Rules.Deferred deferred = new Rules.Deferred();
            seen.put(c, deferred);
            Rule rule = classRule(c);
            deferred.target = rule;
            seen.put(c, rule);
            return rule;
        }

        private Rule classRule(Class<?> c) {
            if (c.isPrimitive() || c.isArray() || c == Object.class || c.getName().startsWith("java.")
                    || c.getName().startsWith("javax.")) {
                throw new NoForm(c, "");
            }
            if (!c.isInterface() && !Modifier.isAbstract(c.getModifiers())) {
                if (UuidIdentifier.class.isAssignableFrom(c)) {
                    return new Rules.UuidId(creator(c, c, UUID.class));
                }
                if (LongIdentifier.class.isAssignableFrom(c)) {
                    return new Rules.LongId(creator(c, c, long.class));
                }
            }
            if (CLOSED_PACKAGES.contains(c.getPackageName())) {
                if (DOMAIN_RECORDS.contains(c)) {
                    return recordRule(c);
                }
                throw new NoForm(c, "");
            }
            Method jsonValue = annotated(c, JsonValue.class);
            if (c.isEnum()) {
                if (jsonValue == null || jsonValue.getReturnType() != String.class) {
                    throw new NoForm(c, "an enum needs a @JsonValue method that returns its text");
                }
                return new Rules.EnumText(c, jsonValue, singleArgCreator(c, String.class));
            }
            if (c.isInterface() || Modifier.isAbstract(c.getModifiers())) {
                throw new NoForm(c, "");
            }
            if (jsonValue != null) {
                Rule inner = under("", jsonValue.getGenericReturnType());
                Invoker creator = singleArgCreator(c, jsonValue.getReturnType());
                if (creator == null && c.isRecord() && c.getRecordComponents().length == 1) {
                    creator = canonical(c);
                }
                if (creator == null) {
                    throw new NoForm(c, "a @JsonValue type needs a @JsonCreator of one argument");
                }
                return new Rules.Value(jsonValue, inner, creator);
            }
            if (c.isRecord()) {
                return recordRule(c);
            }
            Executable creator = jsonCreator(c);
            if (creator != null) {
                return creatorRule(c, creator);
            }
            throw new NoForm(c, "");
        }

        /** Un {@code record}: un objeto con sus componentes (regla 1), con {@code EventMeta} aplanado (regla 2). */
        private Rule recordRule(Class<?> c) {
            List<Rules.Prop> props = new ArrayList<>();
            List<Method> accessors = new ArrayList<>();
            for (RecordComponent component : c.getRecordComponents()) {
                Method accessor = component.getAccessor();
                accessor.setAccessible(true);
                accessors.add(accessor);
                JsonProperty named = accessor.getAnnotation(JsonProperty.class);
                String name = named == null || named.value().isEmpty() ? component.getName() : named.value();
                Rule rule = under("." + component.getName(), component.getGenericType());
                props.add(new Rules.Prop(name, rule, accessor, !accessor.isAnnotationPresent(JsonIgnore.class),
                        omitsEmpty(accessor.getAnnotation(JsonInclude.class)), component.getType() == EventMeta.class));
            }
            List<Rules.Extra> extras = new ArrayList<>();
            for (Method m : c.getDeclaredMethods()) {
                JsonProperty named = m.getAnnotation(JsonProperty.class);
                if (named != null && !accessors.contains(m) && m.getParameterCount() == 0
                        && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    extras.add(new Rules.Extra(named.value(), under("." + m.getName() + "()", m.getGenericReturnType()), m));
                }
            }
            return new Rules.ObjectOf(c, props, extras, canonical(c));
        }

        /** Una clase con {@code @JsonCreator}: un objeto con los parámetros del creador. */
        private Rule creatorRule(Class<?> c, Executable creator) {
            List<Rules.Prop> props = new ArrayList<>();
            Type[] types = creator.getGenericParameterTypes();
            for (int i = 0; i < types.length; i++) {
                JsonProperty named = creator.getParameters()[i].getAnnotation(JsonProperty.class);
                if (named == null || named.value().isEmpty()) {
                    throw new NoForm(c, "every @JsonCreator parameter needs a @JsonProperty name");
                }
                Method accessor;
                try {
                    accessor = c.getMethod(named.value());
                } catch (NoSuchMethodException e) {
                    throw new NoForm(c, "there is no public accessor " + named.value() + "()");
                }
                Rule rule = under("." + named.value(), types[i]);
                props.add(new Rules.Prop(named.value(), rule, accessor, true,
                        omitsEmpty(accessor.getAnnotation(JsonInclude.class)),
                        creator.getParameterTypes()[i] == EventMeta.class));
            }
            return new Rules.ObjectOf(c, props, List.of(), Invoker.of(c, creator));
        }

        private static boolean omitsEmpty(JsonInclude include) {
            return include != null && (include.value() == JsonInclude.Include.NON_EMPTY
                    || include.value() == JsonInclude.Include.NON_DEFAULT);
        }

        private static Invoker canonical(Class<?> c) {
            Class<?>[] types = new Class<?>[c.getRecordComponents().length];
            for (int i = 0; i < types.length; i++) {
                types[i] = c.getRecordComponents()[i].getType();
            }
            try {
                return Invoker.of(c, c.getDeclaredConstructor(types));
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException("a record always has its canonical constructor", e);
            }
        }

        /** El constructor público de un argumento de un identificador con tipo. */
        private static Invoker creator(Class<?> rejected, Class<?> c, Class<?> argument) {
            try {
                return Invoker.of(c, c.getConstructor(argument));
            } catch (NoSuchMethodException e) {
                throw new NoForm(rejected, "there is no public constructor (" + argument.getSimpleName() + ")");
            }
        }

        private static Executable jsonCreator(Class<?> c) {
            for (Constructor<?> k : c.getDeclaredConstructors()) {
                if (k.isAnnotationPresent(JsonCreator.class)) {
                    return k;
                }
            }
            for (Method m : c.getDeclaredMethods()) {
                if (m.isAnnotationPresent(JsonCreator.class) && Modifier.isStatic(m.getModifiers())) {
                    return m;
                }
            }
            return null;
        }

        /** El {@code @JsonCreator} de un solo argumento del tipo dado, o {@code null}. */
        private static Invoker singleArgCreator(Class<?> c, Class<?> argument) {
            Executable creator = jsonCreator(c);
            if (creator == null || creator.getParameterCount() != 1 || creator.getParameterTypes()[0] != argument) {
                return null;
            }
            return Invoker.of(c, creator);
        }

        private static Method annotated(Class<?> c, Class<? extends java.lang.annotation.Annotation> annotation) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.isAnnotationPresent(annotation) && m.getParameterCount() == 0
                        && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    return m;
                }
            }
            return null;
        }
    }

    /** Un constructor o una fábrica estática, con sus fallos traducidos a {@link JsonCodecException}. */
    interface Invoker {

        Object call(Object... args);

        static Invoker of(Class<?> owner, Executable executable) {
            executable.setAccessible(true);
            return args -> {
                try {
                    if (executable instanceof Constructor<?> constructor) {
                        return constructor.newInstance(args);
                    }
                    return ((Method) executable).invoke(null, args);
                } catch (InvocationTargetException e) {
                    throw new JsonCodecException(owner.getName() + " rejected its content: " + e.getCause().getMessage(),
                            e.getCause());
                } catch (ReflectiveOperationException | IllegalArgumentException e) {
                    throw new JsonCodecException("cannot build " + owner.getName() + ": " + e.getMessage(), e);
                }
            };
        }
    }

    /** Llama a un accesor. */
    static Object get(Method accessor, Object target) {
        try {
            return accessor.invoke(target);
        } catch (InvocationTargetException e) {
            throw new JsonCodecException("cannot read " + accessor.getName() + "(): " + e.getCause().getMessage(),
                    e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new JsonCodecException("cannot read " + accessor.getName() + "(): " + e.getMessage(), e);
        }
    }
}
