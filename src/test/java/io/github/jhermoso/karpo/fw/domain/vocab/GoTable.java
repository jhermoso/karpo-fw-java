package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.FieldError;
import io.github.jhermoso.karpo.fw.domain.ValidationException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Lee las tablas de resultados generadas con Go que acompañan a las pruebas del paquete. */
final class GoTable {

    private GoTable() {
    }

    /** Las filas de un recurso del paquete: sin comentarios, con cada columna ya sin comillas. */
    static List<List<String>> rows(String resource) {
        InputStream in = GoTable.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IllegalStateException("missing resource " + resource);
        }
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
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
    static String unquote(String quoted) {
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

    /**
     * El resultado de una operación en el formato de las tablas: "ok " y el texto que da la
     * operación, o "err campo|código|mensaje" si lanza una ValidationException de un solo error.
     */
    static String outcome(Supplier<String> operation) {
        try {
            return "ok " + operation.get();
        } catch (ValidationException e) {
            if (e.errors().size() != 1) {
                return "err? " + e.getMessage();
            }
            FieldError error = e.errors().get(0);
            return "err " + error.field() + "|" + error.code() + "|" + error.message();
        }
    }
}
