package io.github.jhermoso.karpo.fw.json;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;

/** Texto JSON ↔ árbol, con el analizador y el generador de Jackson. */
final class Tree {

    /** Inmutable y seguro entre hilos; sólo se usa para crear analizadores y generadores. */
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private Tree() {
    }

    /** Analiza un documento: exactamente un valor. */
    static Node parse(String text) {
        try (JsonParser parser = MAPPER.createParser(text)) {
            JsonToken first = parser.nextToken();
            if (first == null) {
                throw new JsonCodecException("invalid JSON: the document is empty");
            }
            Node node = value(parser, first);
            if (parser.nextToken() != null) {
                throw new JsonCodecException("invalid JSON: more than one value");
            }
            return node;
        } catch (JacksonException e) {
            throw new JsonCodecException("invalid JSON: " + e.getOriginalMessage(), e);
        }
    }

    private static Node value(JsonParser parser, JsonToken token) {
        return switch (token) {
            case START_OBJECT -> {
                Map<String, Node> fields = new LinkedHashMap<>();
                for (JsonToken t = parser.nextToken(); t != JsonToken.END_OBJECT; t = parser.nextToken()) {
                    String name = parser.currentName();
                    fields.put(name, value(parser, parser.nextToken())); // clave repetida: gana la última, como en Go
                }
                yield new Node.Obj(fields);
            }
            case START_ARRAY -> {
                List<Node> items = new ArrayList<>();
                for (JsonToken t = parser.nextToken(); t != JsonToken.END_ARRAY; t = parser.nextToken()) {
                    items.add(value(parser, t));
                }
                yield new Node.Arr(items);
            }
            case VALUE_STRING -> new Node.Str(parser.getString());
            case VALUE_NUMBER_INT, VALUE_NUMBER_FLOAT -> new Node.Num(parser.getString());
            case VALUE_TRUE -> new Node.Bool(true);
            case VALUE_FALSE -> new Node.Bool(false);
            case VALUE_NULL -> Node.Null.INSTANCE;
            default -> throw new JsonCodecException("invalid JSON: unexpected token " + token);
        };
    }

    /** Escribe el árbol compacto; con {@code sorted}, las claves de cada objeto en orden alfabético. */
    static String write(Node node, boolean sorted) {
        StringWriter out = new StringWriter();
        try (JsonGenerator generator = MAPPER.createGenerator(out)) {
            emit(generator, node, sorted);
        } catch (JacksonException e) {
            throw new JsonCodecException("cannot write JSON: " + e.getOriginalMessage(), e);
        }
        return out.toString();
    }

    private static void emit(JsonGenerator g, Node node, boolean sorted) {
        switch (node) {
            case Node.Obj obj -> {
                g.writeStartObject();
                Map<String, Node> fields = sorted ? new TreeMap<>(obj.fields()) : obj.fields();
                for (Map.Entry<String, Node> e : fields.entrySet()) {
                    g.writeName(e.getKey());
                    emit(g, e.getValue(), sorted);
                }
                g.writeEndObject();
            }
            case Node.Arr arr -> {
                g.writeStartArray();
                for (Node item : arr.items()) {
                    emit(g, item, sorted);
                }
                g.writeEndArray();
            }
            case Node.Str str -> g.writeString(str.value());
            case Node.Num num -> g.writeNumber(num.text());
            case Node.Bool bool -> g.writeBoolean(bool.value());
            case Node.Null _ -> g.writeNull();
        }
    }
}
