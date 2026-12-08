package io.github.jhermoso.karpo.fw.testing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Lee las tablas y los ficheros dorados generados con Go que acompañan a las pruebas. */
public final class Golden {

    private Golden() {
    }

    /** El texto entero de un recurso que vive junto a {@code anchor}. */
    public static String text(Class<?> anchor, String resource) {
        try (InputStream in = anchor.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Las filas de una tabla: sin comentarios, con cada columna entrecomillada ya sin comillas. */
    public static List<List<String>> rows(Class<?> anchor, String resource) {
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new java.io.StringReader(text(anchor, resource)))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                List<String> row = new ArrayList<>();
                for (String column : line.split("\t", -1)) {
                    row.add(column.startsWith("\"") ? unquote(column) : column);
                }
                rows.add(row);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return rows;
    }

    /** Deshace el formato %+q de Go: comillas dobles y escapes ASCII. */
    public static String unquote(String quoted) {
        if (quoted.length() < 2 || !quoted.startsWith("\"") || !quoted.endsWith("\"")) {
            throw new IllegalArgumentException("not a quoted string: " + quoted);
        }
        StringBuilder out = new StringBuilder(quoted.length());
        int end = quoted.length() - 1;
        for (int i = 1; i < end; i++) {
            char c = quoted.charAt(i);
            if (c != '\\') {
                out.append(c);
                continue;
            }
            char e = quoted.charAt(++i);
            switch (e) {
                case 'a' -> out.append('\u0007');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'v' -> out.append('\u000B');
                case '\\', '"' -> out.append(e);
                case 'x' -> {
                    out.append((char) Integer.parseInt(quoted, i + 1, i + 3, 16));
                    i += 2;
                }
                case 'u' -> {
                    out.append((char) Integer.parseInt(quoted, i + 1, i + 5, 16));
                    i += 4;
                }
                case 'U' -> {
                    out.appendCodePoint(Integer.parseInt(quoted, i + 1, i + 9, 16));
                    i += 8;
                }
                default -> throw new IllegalArgumentException("unknown escape \\" + e + " in " + quoted);
            }
        }
        return out.toString();
    }
}
