package io.github.jhermoso.karpo.fw.json;

import io.github.jhermoso.karpo.fw.domain.LongBacked;
import io.github.jhermoso.karpo.fw.domain.LongID;
import io.github.jhermoso.karpo.fw.domain.RawJson;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.UUIDBacked;
import io.github.jhermoso.karpo.fw.domain.vocab.Decimals;
import io.github.jhermoso.karpo.fw.internal.GoFloat;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Las reglas del códec, una clase por forma. */
final class Rules {

    private Rules() {
    }

    private static final Pattern INTEGER = Pattern.compile("-?[0-9]+");

    private static final String NIL_UUID = UUID.NIL.toString();

    /** Ejecuta la fábrica de un tipo traduciendo su rechazo a {@link JsonCodecException}. */
    static <T> T building(String what, java.util.function.Supplier<T> factory) {
        try {
            return factory.get();
        } catch (JsonCodecException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new JsonCodecException(what + " rejected its content: " + e.getMessage(), e);
        }
    }

    private static long integer(Node node, long min, long max) {
        if (!(node instanceof Node.Num num)) {
            throw Rule.mismatch("a number", node);
        }
        if (!INTEGER.matcher(num.text()).matches()) {
            throw new JsonCodecException("expected an integer but found " + num.text());
        }
        try {
            long value = Long.parseLong(num.text());
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException e) {
            // fuera del rango de long: cae al error de abajo
        }
        throw new JsonCodecException("the number " + num.text() + " is out of range");
    }

    static final Rule STRING = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Str((String) value);
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Str str) {
                return str.value();
            }
            throw mismatch("a string", node);
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return node instanceof Node.Str str && str.value().isEmpty();
        }

        @Override
        boolean isEmpty(Object value) {
            return ((String) value).isEmpty();
        }

        @Override
        Object empty() {
            return "";
        }
    };

    static final Rule BOOL = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Bool((Boolean) value);
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Bool bool) {
                return bool.value();
            }
            throw mismatch("a boolean", node);
        }

        @Override
        boolean isEmpty(Object value) {
            return !((Boolean) value);
        }

        @Override
        Object empty() {
            return Boolean.FALSE;
        }
    };

    static final Rule INT = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Num(value.toString());
        }

        @Override
        Object read(Node node) {
            return (int) integer(node, Integer.MIN_VALUE, Integer.MAX_VALUE);
        }

        @Override
        boolean isEmpty(Object value) {
            return (Integer) value == 0;
        }

        @Override
        Object empty() {
            return 0;
        }
    };

    static final Rule LONG = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Num(value.toString());
        }

        @Override
        Object read(Node node) {
            return integer(node, Long.MIN_VALUE, Long.MAX_VALUE);
        }

        @Override
        boolean isEmpty(Object value) {
            return (Long) value == 0L;
        }

        @Override
        Object empty() {
            return 0L;
        }
    };

    static final Rule DOUBLE = new Rule() {
        @Override
        Node write(Object value) {
            double d = (Double) value;
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new JsonCodecException("a number that is not finite has no JSON form");
            }
            return new Node.Num(GoFloat.json(d));
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Num num)) {
                throw mismatch("a number", node);
            }
            double d = Double.parseDouble(num.text());
            if (Double.isInfinite(d)) {
                throw new JsonCodecException("the number " + num.text() + " is out of range");
            }
            return d;
        }

        @Override
        boolean isEmpty(Object value) {
            return (Double) value == 0d;
        }

        @Override
        Object empty() {
            return 0d;
        }
    };

    /** Regla 13: cadena con el texto canónico; se lee de una cadena o de un número, sin exponente. */
    static final Rule DECIMAL = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Str(Decimals.toPlain((BigDecimal) value));
        }

        @Override
        Object read(Node node) {
            String text = switch (node) {
                case Node.Str str -> str.value();
                case Node.Num num -> num.text();
                default -> throw mismatch("a decimal as a string or a number", node);
            };
            return building("the decimal", () -> Decimals.parse(text));
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return STRING.readsAsAbsent(node);
        }
    };

    /** Regla 6: RFC 3339 en UTC con «Z» y la fracción sin ceros finales. */
    static final Rule INSTANT = new Rule() {
        @Override
        Node write(Object value) {
            Instant instant = (Instant) value;
            OffsetDateTime utc = instant.atOffset(ZoneOffset.UTC);
            StringBuilder b = new StringBuilder(32);
            b.append(utc.toLocalDate()).append('T');
            two(b, utc.getHour()).append(':');
            two(b, utc.getMinute()).append(':');
            two(b, utc.getSecond());
            int nanos = utc.getNano();
            if (nanos != 0) {
                String fraction = Integer.toString(1_000_000_000 + nanos).substring(1);
                int end = fraction.length();
                while (fraction.charAt(end - 1) == '0') {
                    end--;
                }
                b.append('.').append(fraction, 0, end);
            }
            return new Node.Str(b.append('Z').toString());
        }

        private StringBuilder two(StringBuilder b, int n) {
            return b.append((char) ('0' + n / 10)).append((char) ('0' + n % 10));
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Str str)) {
                throw mismatch("a time as a string", node);
            }
            return building("the time", () -> OffsetDateTime.parse(str.value()).toInstant());
        }
    };

    /** Entero opcional: {@code 0} es ausencia, como el {@code omitempty} de Go. */
    static final Rule OPTIONAL_LONG = new Rule() {
        @Override
        Node write(Object value) {
            OptionalLong optional = (OptionalLong) value;
            return optional.isPresent() ? new Node.Num(Long.toString(optional.getAsLong())) : Node.Null.INSTANCE;
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Null) {
                return OptionalLong.empty();
            }
            long value = integer(node, Long.MIN_VALUE, Long.MAX_VALUE);
            return value == 0 ? OptionalLong.empty() : OptionalLong.of(value);
        }

        @Override
        Object absent() {
            return OptionalLong.empty();
        }

        @Override
        boolean omitted(Object value) {
            return ((OptionalLong) value).isEmpty();
        }

        @Override
        boolean isEmpty(Object value) {
            return ((OptionalLong) value).isEmpty();
        }

        @Override
        Object empty() {
            return OptionalLong.empty();
        }
    };

    /** Regla 7: el valor incrustado; al leer, el subárbol reescrito compacto. */
    static final Rule RAW = new Rule() {
        @Override
        Node write(Object value) {
            return Tree.parse(((RawJson) value).text());
        }

        @Override
        Object read(Node node) {
            return new RawJson(Tree.write(node, false));
        }
    };

    private static boolean absentUuid(Node node) {
        return node instanceof Node.Str str && (str.value().isEmpty() || str.value().equals(NIL_UUID));
    }

    private static UUID uuid(Node node) {
        if (!(node instanceof Node.Str str)) {
            throw Rule.mismatch("an identifier as a string", node);
        }
        return building("the identifier", () -> UUID.parse(str.value()));
    }

    /** Regla 5: la cadena canónica. */
    static final Rule UUID_RULE = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Str(value.toString());
        }

        @Override
        Object read(Node node) {
            return uuid(node);
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return absentUuid(node);
        }
    };

    /** Regla 5: un número. */
    static final Rule LONG_ID = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Num(Long.toString(((LongID) value).value()));
        }

        @Override
        Object read(Node node) {
            return new LongID(integer(node, Long.MIN_VALUE, Long.MAX_VALUE));
        }
    };

    /** Regla 5: un identificador con tipo sobre {@code UUID} es su cadena canónica. */
    static final class UuidId extends Rule {

        private final Shapes.Invoker constructor;

        UuidId(Shapes.Invoker constructor) {
            this.constructor = constructor;
        }

        @Override
        Node write(Object value) {
            return new Node.Str(((UUIDBacked) value).baseUuid().toString());
        }

        @Override
        Object read(Node node) {
            return constructor.call(uuid(node));
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return absentUuid(node);
        }
    }

    /** Regla 5: un identificador con tipo sobre {@code LongID} es {@code {"LongID": n}}, como en Go. */
    static final class LongId extends Rule {

        private static final String KEY = "LongID";

        private final Shapes.Invoker constructor;

        LongId(Shapes.Invoker constructor) {
            this.constructor = constructor;
        }

        @Override
        Node write(Object value) {
            Map<String, Node> fields = new LinkedHashMap<>();
            fields.put(KEY, new Node.Num(Long.toString(((LongBacked) value).baseLong())));
            return new Node.Obj(fields);
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object with the key " + KEY, node);
            }
            Node number = obj.fields().get(KEY);
            if (number == null) {
                throw new JsonCodecException("required property " + GoText.quote(KEY) + " is missing");
            }
            return constructor.call(integer(number, Long.MIN_VALUE, Long.MAX_VALUE));
        }
    }

    /** Reglas 8 y 9: una cadena, con la función de texto y la fábrica del tipo. */
    static final class Text<T> extends Rule {

        private final Class<T> type;
        private final Function<T, String> toText;
        private final Function<String, T> fromText;

        Text(Class<T> type, Function<T, String> toText, Function<String, T> fromText) {
            this.type = type;
            this.toText = toText;
            this.fromText = fromText;
        }

        @Override
        Node write(Object value) {
            return new Node.Str(toText.apply(type.cast(value)));
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Str str)) {
                throw mismatch("a string", node);
            }
            return building(type.getName(), () -> fromText.apply(str.value()));
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return STRING.readsAsAbsent(node);
        }
    }

    /** Un {@code enum} con texto declarado ({@code @JsonValue}); un texto desconocido lanza. */
    static final class EnumText extends Rule {

        private final Class<?> type;
        private final Method text;
        private final Shapes.Invoker creator; // null: se busca entre los textos de las constantes
        private final Map<String, Object> byText = new HashMap<>();

        EnumText(Class<?> type, Method text, Shapes.Invoker creator) {
            this.type = type;
            this.text = text;
            this.creator = creator;
            for (Object constant : type.getEnumConstants()) {
                byText.put((String) Shapes.get(text, constant), constant);
            }
        }

        @Override
        Node write(Object value) {
            return new Node.Str((String) Shapes.get(text, value));
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Str str)) {
                throw mismatch("a string", node);
            }
            if (creator != null) {
                return creator.call(str.value());
            }
            Object constant = byText.get(str.value());
            if (constant == null) {
                throw new JsonCodecException("unknown value " + GoText.quote(str.value()) + " for " + type.getName());
            }
            return constant;
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return STRING.readsAsAbsent(node);
        }
    }

    /** Un tipo con un método {@code @JsonValue}: sale con la forma de lo que ese método devuelve. */
    static final class Value extends Rule {

        private final Method value;
        private final Rule inner;
        private final Shapes.Invoker creator;

        Value(Method value, Rule inner, Shapes.Invoker creator) {
            this.value = value;
            this.inner = inner;
            this.creator = creator;
        }

        @Override
        Node write(Object v) {
            return inner.write(Shapes.get(value, v));
        }

        @Override
        Object read(Node node) {
            return creator.call(inner.read(node));
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return inner.readsAsAbsent(node);
        }
    }

    /** Reglas 3 y 4: un opcional vacío no escribe la clave; ausente, {@code null} o el valor cero de Go se leen vacíos. */
    static final class OptionalOf extends Rule {

        private final Rule inner;

        OptionalOf(Rule inner) {
            this.inner = inner;
        }

        @Override
        Node write(Object value) {
            Optional<?> optional = (Optional<?>) value;
            return optional.isPresent() ? inner.write(optional.get()) : Node.Null.INSTANCE;
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Null || inner.readsAsAbsent(node)) {
                return Optional.empty();
            }
            return Optional.of(inner.read(node));
        }

        @Override
        Object absent() {
            return Optional.empty();
        }

        @Override
        boolean omitted(Object value) {
            return ((Optional<?>) value).isEmpty();
        }

        @Override
        boolean isEmpty(Object value) {
            return ((Optional<?>) value).isEmpty();
        }

        @Override
        Object empty() {
            return Optional.empty();
        }
    }

    /** Una lista: siempre {@code []} al escribir; {@code null} se lee como vacía. */
    static final class ListOf extends Rule {

        private final Rule inner;

        ListOf(Rule inner) {
            this.inner = inner;
        }

        @Override
        Node write(Object value) {
            List<Node> items = new ArrayList<>();
            for (Object item : (List<?>) value) {
                items.add(inner.write(item));
            }
            return new Node.Arr(items);
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Null) {
                return List.of();
            }
            if (!(node instanceof Node.Arr arr)) {
                throw mismatch("an array", node);
            }
            List<Object> items = new ArrayList<>(arr.items().size());
            for (Node item : arr.items()) {
                items.add(inner.read(item));
            }
            return Collections.unmodifiableList(items);
        }

        @Override
        boolean isEmpty(Object value) {
            return ((List<?>) value).isEmpty();
        }

        @Override
        Object empty() {
            return List.of();
        }
    }

    /** Un mapa de clave {@code String}: un objeto; {@code null} se lee como vacío. */
    static final class MapOf extends Rule {

        private final Rule inner;

        MapOf(Rule inner) {
            this.inner = inner;
        }

        @Override
        Node write(Object value) {
            Map<String, Node> fields = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) {
                fields.put((String) e.getKey(), inner.write(e.getValue()));
            }
            return new Node.Obj(fields);
        }

        @Override
        Object read(Node node) {
            if (node instanceof Node.Null) {
                return Map.of();
            }
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object", node);
            }
            Map<String, Object> entries = new LinkedHashMap<>();
            for (Map.Entry<String, Node> e : obj.fields().entrySet()) {
                entries.put(e.getKey(), inner.read(e.getValue()));
            }
            return Collections.unmodifiableMap(entries);
        }

        @Override
        boolean isEmpty(Object value) {
            return ((Map<?, ?>) value).isEmpty();
        }

        @Override
        Object empty() {
            return Map.of();
        }
    }

    /**
     * Una propiedad de un objeto.
     *
     * @param name la clave
     * @param rule la regla de su tipo
     * @param accessor el método que da el valor
     * @param written si el valor del accesor se escribe (no lleva {@code @JsonIgnore})
     * @param omitsEmpty si lleva el {@code omitempty} de Go: el valor vacío no escribe la clave y la
     *     clave ausente se lee como el valor vacío
     * @param flattened si es el {@code EventMeta}, cuyas claves van al nivel del objeto (regla 2)
     */
    record Prop(String name, Rule rule, Method accessor, boolean written, boolean omitsEmpty, boolean flattened) {
    }

    /**
     * Una clave que sólo se escribe: un método {@code @JsonProperty} que no es un componente.
     *
     * @param name la clave
     * @param rule la regla del tipo que devuelve
     * @param method el método
     */
    record Extra(String name, Rule rule, Method method) {
    }

    /** Un objeto con propiedades: un {@code record} o una clase con {@code @JsonCreator}. */
    static final class ObjectOf extends Rule {

        private final Class<?> type;
        private final List<Prop> props;
        private final List<Extra> extras;
        private final Shapes.Invoker creator;

        ObjectOf(Class<?> type, List<Prop> props, List<Extra> extras, Shapes.Invoker creator) {
            this.type = type;
            this.props = List.copyOf(props);
            this.extras = List.copyOf(extras);
            this.creator = creator;
        }

        @Override
        Node write(Object value) {
            Map<String, Node> fields = new LinkedHashMap<>();
            for (Prop prop : props) {
                if (!prop.written()) {
                    continue;
                }
                Object v = Shapes.get(prop.accessor(), value);
                if (v == null) {
                    throw new JsonCodecException("property " + GoText.quote(prop.name()) + " of " + type.getName()
                            + " is null");
                }
                if (prop.flattened()) {
                    fields.putAll(((Node.Obj) prop.rule().write(v)).fields());
                } else if (!(prop.omitsEmpty() ? prop.rule().isEmpty(v) : prop.rule().omitted(v))) {
                    fields.put(prop.name(), prop.rule().write(v));
                }
            }
            for (Extra extra : extras) {
                fields.put(extra.name(), extra.rule().write(Shapes.get(extra.method(), value)));
            }
            return new Node.Obj(fields);
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object", node);
            }
            Object[] args = new Object[props.size()];
            for (int i = 0; i < args.length; i++) {
                Prop prop = props.get(i);
                if (prop.flattened()) {
                    args[i] = prop.rule().read(node);
                    continue;
                }
                Node child = obj.fields().get(prop.name());
                try {
                    if (prop.omitsEmpty() && (child == null || child instanceof Node.Null)) {
                        args[i] = prop.rule().empty();
                    } else {
                        args[i] = child == null ? prop.rule().absent() : prop.rule().read(child);
                    }
                } catch (JsonCodecException e) {
                    throw new JsonCodecException("property " + GoText.quote(prop.name()) + ": " + e.getMessage(),
                            e.getCause());
                }
            }
            return creator.call(args);
        }
    }

    /** La regla de una clase que aún se está construyendo: corta los ciclos. */
    static final class Deferred extends Rule {

        Rule target;

        @Override
        Node write(Object value) {
            return target.write(value);
        }

        @Override
        Object read(Node node) {
            return target.read(node);
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return target.readsAsAbsent(node);
        }

        // Lo demás no se delega: sólo llegan aquí, por un ciclo, las reglas de objeto y las de
        // @JsonValue, que no cambian lo que hereda de Rule.
    }
}
