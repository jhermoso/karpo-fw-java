package io.github.jhermoso.karpo.fw.domain.vocab;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Las reglas de validación de documentos por país y tipo. Son enchufables; las reglas españolas
 * con dígito de control vienen incluidas.
 */
public final class DocumentRules {

    private static final Map<String, DocumentRule> RULES = new ConcurrentHashMap<>();

    static {
        register(CountryCode.SPAIN, DocumentKind.NATIONAL_ID, builtIn(CheckDigits::esDni));
        register(CountryCode.SPAIN, DocumentKind.RESIDENT_CARD, builtIn(CheckDigits::esNie));
        register(CountryCode.SPAIN, DocumentKind.TAX_ID, builtIn(CheckDigits::esNif));
        register(CountryCode.SPAIN, DocumentKind.SOCIAL_SECURITY, builtIn(CheckDigits::esNss));
    }

    private DocumentRules() {
    }

    /** Fija la regla de validación de un tipo de documento para un país. */
    public static void register(CountryCode country, DocumentKind kind, DocumentRule rule) {
        RULES.put(key(country, kind), Objects.requireNonNull(rule, "rule"));
    }

    /** La regla de ese país y tipo, si la hay. */
    static Optional<DocumentRule> find(CountryCode country, DocumentKind kind) {
        return Optional.ofNullable(RULES.get(key(country, kind)));
    }

    /** Una regla del paquete, que devuelve el mensaje de error ("" = válido) y mide por bytes. */
    static DocumentRule builtIn(UnaryOperator<String> rule) {
        return number -> Optional.of(rule.apply(Vocab.bytes(number))).filter(message -> !message.isEmpty());
    }

    private static String key(CountryCode country, DocumentKind kind) {
        return country.value() + "/" + kind.value();
    }
}
