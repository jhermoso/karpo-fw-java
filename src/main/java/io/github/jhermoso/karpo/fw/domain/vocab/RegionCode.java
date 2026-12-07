package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.ValidationException;
import io.github.jhermoso.karpo.fw.internal.GoText;

/**
 * Un código de subdivisión ISO 3166-2 ("ES-MD", "ES-CT", "PT-11"): el código de país, un guion y de
 * 1 a 3 letras o dígitos. La parte del país debe ser un {@link CountryCode} válido.
 */
public record RegionCode(String value) {

    /** Valida un código ISO 3166-2 (sin distinguir mayúsculas). */
    public RegionCode {
        String c = GoText.toUpper(GoText.trimSpace(value));
        int dash = c.indexOf('-');
        String sub = dash < 0 ? "" : c.substring(dash + 1);
        if (dash < 0 || GoText.utf8Length(sub) > 3 || !Vocab.alnum(sub)) {
            throw Vocab.invalid("region", "iso3166_2", "invalid ISO 3166-2 region " + Vocab.quote(value));
        }
        try {
            CountryCode.of(c.substring(0, dash));
        } catch (ValidationException _) {
            throw Vocab.invalid("region", "iso3166_2", "invalid country in region " + Vocab.quote(value));
        }
        value = c;
    }

    /** Valida un código ISO 3166-2 (sin distinguir mayúsculas). */
    public static RegionCode of(String s) {
        return new RegionCode(s);
    }

    /** El país de la región. */
    public CountryCode country() {
        return CountryCode.of(value.substring(0, value.indexOf('-')));
    }

    /** El código. */
    @Override
    public String toString() {
        return value;
    }
}
