package io.github.jhermoso.karpo.fw.json;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.Page;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.traits.AuditStamp;
import io.github.jhermoso.karpo.fw.domain.traits.FieldChange;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import io.github.jhermoso.karpo.fw.domain.vocab.CountryCode;
import io.github.jhermoso.karpo.fw.domain.vocab.CurrencyCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Description;
import io.github.jhermoso.karpo.fw.domain.vocab.DocumentKind;
import io.github.jhermoso.karpo.fw.domain.vocab.FactReference;
import io.github.jhermoso.karpo.fw.domain.vocab.Identification;
import io.github.jhermoso.karpo.fw.domain.vocab.LanguageCode;
import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.Name;
import io.github.jhermoso.karpo.fw.domain.vocab.Premises;
import io.github.jhermoso.karpo.fw.domain.vocab.RegionCode;
import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.TagSet;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import io.github.jhermoso.karpo.fw.internal.GoText;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Regla 14 de docs/correspondencias.md, §1.4: la forma JSON de los tipos del dominio que la tienen
 * en Go, uno a uno. El dominio no lleva anotaciones: su forma se declara aquí.
 *
 * <p><strong>Concurrencia:</strong> las reglas son inmutables.
 */
final class Domain {

    private Domain() {
    }

    /** Cómo se trata una clave de un objeto del dominio. */
    private enum Mode {
        /** Se escribe siempre; ausente es un error (salvo que la regla sepa leer la ausencia). */
        REQUIRED,
        /** El {@code omitempty}/{@code omitzero} de Go: vacío no se escribe; ausente o {@code null} es vacío. */
        OMIT_EMPTY,
        /** Se escribe siempre; ausente, {@code null} o el valor cero de Go se leen como el valor por defecto. */
        LENIENT
    }

    private record Field(String key, Rule rule, Function<Object, Object> getter, Mode mode, Object fallback) {
    }

    private static <T> Field field(String key, Rule rule, Function<T, Object> getter) {
        return fieldOf(key, rule, getter, Mode.REQUIRED, null);
    }

    private static <T> Field omitEmpty(String key, Rule rule, Function<T, Object> getter) {
        return fieldOf(key, rule, getter, Mode.OMIT_EMPTY, null);
    }

    private static <T> Field lenient(String key, Rule rule, Function<T, Object> getter, Object fallback) {
        return fieldOf(key, rule, getter, Mode.LENIENT, fallback);
    }

    @SuppressWarnings("unchecked") // la regla de un tipo sólo recibe valores de ese tipo
    private static <T> Field fieldOf(String key, Rule rule, Function<T, Object> getter, Mode mode, Object fallback) {
        return new Field(key, rule, (Function<Object, Object>) (Function<?, Object>) getter, mode, fallback);
    }

    /** Un objeto con claves fijas, construido con el constructor o la fábrica del tipo. */
    private static final class Shape extends Rule {

        private final Class<?> type;
        private final List<Field> fields;
        private final Function<Object[], Object> creator;

        Shape(Class<?> type, Function<Object[], Object> creator, Field... fields) {
            this.type = type;
            this.fields = List.of(fields);
            this.creator = creator;
        }

        @Override
        Node write(Object value) {
            Map<String, Node> out = new LinkedHashMap<>();
            for (Field f : fields) {
                Object v = f.getter().apply(value);
                if (f.mode() != Mode.OMIT_EMPTY || !f.rule().isEmpty(v)) {
                    out.put(f.key(), f.rule().write(v));
                }
            }
            return new Node.Obj(out);
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object", node);
            }
            Object[] args = new Object[fields.size()];
            for (int i = 0; i < args.length; i++) {
                Field f = fields.get(i);
                Node child = obj.fields().get(f.key());
                boolean missing = child == null || child instanceof Node.Null;
                try {
                    if (missing && f.mode() == Mode.OMIT_EMPTY) {
                        args[i] = f.rule().empty();
                    } else if (f.mode() == Mode.LENIENT && (missing || f.rule().readsAsAbsent(child))) {
                        args[i] = f.fallback();
                    } else {
                        args[i] = child == null ? f.rule().absent() : f.rule().read(child);
                    }
                } catch (JsonCodecException e) {
                    throw new JsonCodecException("property " + GoText.quote(f.key()) + ": " + e.getMessage(),
                            e.getCause());
                }
            }
            return Rules.building(type.getName(), () -> creator.apply(args));
        }
    }

    /** Rellena la tabla de tipos con regla propia con los del dominio. */
    static void register(Map<Class<?>, Rule> rules) {
        Rule name = rules.get(Name.class);
        Rule description = new Rules.OptionalOf(rules.get(Description.class));
        Rule country = rules.get(CountryCode.class);
        Rule optionalInstant = new Rules.OptionalOf(Rules.INSTANT);

        Rule documentKind = new Rules.Text<>(DocumentKind.class, DocumentKind::value, DocumentKind::new);
        rules.put(DocumentKind.class, documentKind);
        rules.put(LanguageCode.class, LANGUAGE);
        rules.put(TagSet.class, TAG_SET);
        rules.put(Actor.class, ACTOR);
        rules.put(FieldChange.class, FIELD_CHANGE);

        rules.put(Money.class, new Shape(Money.class,
                a -> new Money((BigDecimal) a[0], (CurrencyCode) a[1]),
                field("amount", Rules.DECIMAL, Money::amount),
                lenient("currency", rules.get(CurrencyCode.class), Money::currency, null)));

        rules.put(ValidPeriod.class, new Shape(ValidPeriod.class,
                a -> new ValidPeriod((Instant) a[0], optional(a[1])),
                lenient("from", Rules.INSTANT, ValidPeriod::from, null),
                omitEmpty("to", optionalInstant, ValidPeriod::to)));

        rules.put(FactReference.class, new Shape(FactReference.class,
                a -> new FactReference((UUID) a[0], (String) a[1]),
                field("factId", Rules.UUID_RULE, FactReference::factId),
                field("factTypeCode", Rules.STRING, FactReference::typeCode)));

        rules.put(Identification.class, new Shape(Identification.class,
                a -> new Identification((DocumentKind) a[0], (CountryCode) a[1], (String) a[2]),
                field("kind", documentKind, Identification::kind),
                field("country", country, Identification::country),
                field("number", Rules.STRING, Identification::number)));

        rules.put(RegulationSource.class, new Shape(RegulationSource.class,
                a -> new RegulationSource((Name) a[0], optional(a[1]), list(a[2]), list(a[3]), (Boolean) a[4],
                        optional(a[5])),
                field("name", name, RegulationSource::name),
                omitEmpty("description", description, RegulationSource::description),
                omitEmpty("countries", new Rules.ListOf(country), RegulationSource::countries),
                omitEmpty("regions", new Rules.ListOf(rules.get(RegionCode.class)), RegulationSource::regions),
                omitEmpty("internalPolicy", Rules.BOOL, RegulationSource::internalPolicy),
                omitEmpty("justification", description, RegulationSource::justification)));

        rules.put(AuditStamp.class, new Shape(AuditStamp.class,
                a -> new AuditStamp((Instant) a[0], (Actor) a[1], optional(a[2]), optional(a[3])),
                field("createdAt", Rules.INSTANT, AuditStamp::createdAt),
                field("createdBy", ACTOR, AuditStamp::createdBy),
                omitEmpty("modifiedAt", optionalInstant, AuditStamp::modifiedAt),
                omitEmpty("modifiedBy", new Rules.OptionalOf(ACTOR), AuditStamp::modifiedBy)));

        rules.put(FieldError.class, new Shape(FieldError.class,
                a -> new FieldError((String) a[0], (String) a[1], (String) a[2]),
                field("field", Rules.STRING, FieldError::field),
                field("code", Rules.STRING, FieldError::code),
                field("message", Rules.STRING, FieldError::message)));

        // Go no pone etiquetas: las claves son los nombres de los campos, con mayúscula inicial.
        rules.put(Premises.class, new Shape(Premises.class,
                a -> new Premises((String) a[0], (String) a[1], (String) a[2], (String) a[3], (String) a[4],
                        (String) a[5], (String) a[6]),
                lenient("Number", Rules.STRING, Premises::number, ""),
                lenient("Qualifier", Rules.STRING, Premises::qualifier, ""),
                lenient("Block", Rules.STRING, Premises::block, ""),
                lenient("Portal", Rules.STRING, Premises::portal, ""),
                lenient("Staircase", Rules.STRING, Premises::staircase, ""),
                lenient("Floor", Rules.STRING, Premises::floor, ""),
                lenient("Door", Rules.STRING, Premises::door, "")));
    }

    @SuppressWarnings("unchecked") // la regla OptionalOf de la clave devuelve un Optional del tipo del componente
    private static <T> Optional<T> optional(Object value) {
        return (Optional<T>) value;
    }

    @SuppressWarnings("unchecked") // la regla ListOf de la clave devuelve una lista del tipo del componente
    private static <T> List<T> list(Object value) {
        return (List<T>) value;
    }

    /** {@code LanguageCode}: en Go no tiene campos exportados, así que sale {@code {}} y no se puede leer. */
    private static final Rule LANGUAGE = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Obj(Map.of());
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj)) {
                throw mismatch("an object", node);
            }
            throw new JsonCodecException("a LanguageCode cannot be read back: its JSON form carries no code");
        }

        @Override
        boolean readsAsAbsent(Node node) {
            return node instanceof Node.Obj;
        }
    };

    /** {@code TagSet}: como {@code LanguageCode}, sale {@code {}}; se lee el conjunto vacío. */
    private static final Rule TAG_SET = new Rule() {
        @Override
        Node write(Object value) {
            return new Node.Obj(Map.of());
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj)) {
                throw mismatch("an object", node);
            }
            return TagSet.EMPTY;
        }
    };

    /** {@code Actor}: {@code partyId} siempre (todo ceros para el sistema) y {@code name}. */
    private static final Rule ACTOR = new Rule() {
        @Override
        Node write(Object value) {
            Actor actor = (Actor) value;
            Map<String, Node> out = new LinkedHashMap<>();
            out.put("partyId", Rules.UUID_RULE.write(actor.partyId()));
            out.put("name", new Node.Str(actor.name()));
            return new Node.Obj(out);
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object", node);
            }
            Node name = obj.fields().get("name");
            if (name == null) {
                throw new JsonCodecException("property \"name\": required property is missing");
            }
            if (!(name instanceof Node.Str text)) {
                throw new JsonCodecException("property \"name\": " + mismatch("a string", name).getMessage());
            }
            Node party = obj.fields().get("partyId");
            if (party instanceof Node.Str id && id.value().isEmpty()) {
                throw new JsonCodecException("property \"partyId\": an empty string is not an identifier");
            }
            if (party == null || party instanceof Node.Null || Rules.UUID_RULE.readsAsAbsent(party)) {
                if (text.value().equals(Actor.SYSTEM.name())) {
                    return Actor.SYSTEM;
                }
                throw new JsonCodecException("an actor without partyId must be the system actor, but its name is "
                        + GoText.quote(text.value()));
            }
            UUID partyId;
            try {
                partyId = (UUID) Rules.UUID_RULE.read(party);
            } catch (JsonCodecException e) {
                throw new JsonCodecException("property \"partyId\": " + e.getMessage(), e.getCause());
            }
            return Rules.building(Actor.class.getName(), () -> Actor.of(partyId, text.value()));
        }
    };

    /** Un valor cualquiera, como el {@code any} de Go: se escribe por su clase y se lee sin tipo. */
    private static final Rule ANY = new Rule() {
        @Override
        Node write(Object value) {
            return Shapes.writeDynamic(value);
        }

        @Override
        Object read(Node node) {
            return switch (node) {
                case Node.Str s -> s.value();
                case Node.Bool b -> b.value();
                case Node.Num n -> Double.valueOf(n.text());
                case Node.Null ignored -> null;
                case Node.Arr a -> {
                    List<Object> items = new ArrayList<>(a.items().size());
                    for (Node item : a.items()) {
                        items.add(read(item));
                    }
                    yield Collections.unmodifiableList(items);
                }
                case Node.Obj o -> {
                    Map<String, Object> fields = new LinkedHashMap<>();
                    o.fields().forEach((k, v) -> fields.put(k, read(v)));
                    yield Collections.unmodifiableMap(fields);
                }
            };
        }
    };

    /** {@code FieldChange}: {@code field}, y {@code old} y {@code new} sólo si están. */
    private static final Rule FIELD_CHANGE = new Rule() {
        @Override
        Node write(Object value) {
            FieldChange change = (FieldChange) value;
            Map<String, Node> out = new LinkedHashMap<>();
            out.put("field", new Node.Str(change.field()));
            change.oldValue().ifPresent(v -> out.put("old", ANY.write(v)));
            change.newValue().ifPresent(v -> out.put("new", ANY.write(v)));
            return new Node.Obj(out);
        }

        @Override
        Object read(Node node) {
            if (!(node instanceof Node.Obj obj)) {
                throw mismatch("an object", node);
            }
            Node field = obj.fields().get("field");
            if (!(field instanceof Node.Str text)) {
                throw new JsonCodecException("property \"field\": "
                        + (field == null ? "required property is missing" : mismatch("a string", field).getMessage()));
            }
            return new FieldChange(text.value(), any(obj.fields().get("old")), any(obj.fields().get("new")));
        }

        private Optional<Object> any(Node node) {
            return node == null ? Optional.empty() : Optional.ofNullable(ANY.read(node));
        }
    };

    /** Lo que escribe un elemento de una página cuya clase sólo se conoce en ejecución. */
    static final Rule DYNAMIC_PAGE = page(ANY);

    /** {@code Page<T>}: las cinco claves; {@code items} siempre, y {@code null} se lee como vacía. */
    static Rule page(Rule item) {
        return new Shape(Page.class,
                a -> new Page<>(list(a[0]), (Long) a[1], (Long) a[2], (Integer) a[3], (Long) a[4]),
                field("items", new Rules.ListOf(item), (Page<?> p) -> p.items()),
                field("total", Rules.LONG, (Page<?> p) -> p.total()),
                field("number", Rules.LONG, (Page<?> p) -> p.number()),
                field("size", Rules.INT, (Page<?> p) -> p.size()),
                field("totalPages", Rules.LONG, (Page<?> p) -> p.totalPages()));
    }
}
