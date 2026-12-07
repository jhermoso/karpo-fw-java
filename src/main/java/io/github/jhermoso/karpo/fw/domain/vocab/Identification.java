package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Objects;
import java.util.Optional;

/**
 * El número de un documento de identificación de un tipo dado, emitido por un país. El número se
 * normaliza (mayúsculas, sin espacios, guiones ni puntos) antes de validarse. Las reglas por país
 * son enchufables ({@link DocumentRules#register}); los tipos sin regla de país se comprueban con
 * una regla genérica (de 3 a 20 letras o dígitos; los pasaportes, de 5 a 20).
 */
public record Identification(DocumentKind kind, CountryCode country, String number) {

    public Identification {
        Objects.requireNonNull(kind, "kind");
        String n = GoText.toUpper(CheckDigits.remove(GoText.trimSpace(number), " -."));
        if (country == null) {
            throw Vocab.invalid("country", "required", "country is required");
        }
        DocumentRule rule = DocumentRules.find(country, kind).orElseGet(() -> generic(kind));
        Optional<String> message = rule.check(n);
        if (message.isPresent()) {
            throw Vocab.invalid("number", kind.value(), message.get());
        }
        number = n;
    }

    /** Normaliza y valida un número de documento. */
    public static Identification of(DocumentKind kind, CountryCode country, String number) {
        return new Identification(kind, country, number);
    }

    private static DocumentRule generic(DocumentKind kind) {
        int lo = kind.equals(DocumentKind.PASSPORT) ? 5 : 3;
        return DocumentRules.builtIn(n -> {
            if (n.length() < lo || n.length() > 20 || !Vocab.alnum(n)) {
                return "document number must have " + lo + " to 20 letters or digits";
            }
            return "";
        });
    }

    /** Devuelve "ES/tax_id:B12345674". */
    @Override
    public String toString() {
        return country + "/" + kind + ":" + number;
    }
}
