package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;

/**
 * Un número de cuenta bancaria internacional (ISO 13616): código de país, dos dígitos de control y
 * hasta 30 letras o dígitos, verificado con ISO 7064 MOD 97-10. La longitud y el formato de cada
 * país pertenecen a los datos de referencia, no al valor.
 */
public record IBAN(String value) {

    /** Normaliza (mayúsculas, sin espacios) y valida un IBAN. */
    public IBAN {
        String v = Vocab.bytes(GoText.toUpper(String.join("", GoText.fields(value))));
        if (v.length() < 15 || v.length() > 34 || !Vocab.letters(v.substring(0, 2))
            || !Vocab.digits(v.substring(2, 4)) || !Vocab.alnum(v.substring(4))) {
            throw Vocab.invalid("iban", "format",
                "IBAN must be a country code, 2 check digits and up to 30 letters or digits");
        }
        if (mod97(v.substring(4) + v.substring(0, 4)) != 1) {
            throw Vocab.invalid("iban", "check_digit", "IBAN check digits do not match");
        }
        value = v;
    }

    /** Normaliza y valida un IBAN. */
    public static IBAN of(String s) {
        return new IBAN(s);
    }

    /** El código ISO 3166 alfa-2 del IBAN. */
    public String country() {
        return value.substring(0, 2);
    }

    /** La forma en papel, en grupos de cuatro caracteres. */
    public String formatted() {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < value.length(); k++) {
            if (k > 0 && k % 4 == 0) {
                b.append(' ');
            }
            b.append(value.charAt(k));
        }
        return b.toString();
    }

    /** La forma electrónica (sin espacios). */
    @Override
    public String toString() {
        return value;
    }

    /** El valor módulo 97, dígito a dígito, contando las letras como 10..35. */
    private static int mod97(String s) {
        int m = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 'A') {
                m = (m * 100 + (c - 'A') + 10) % 97;
            } else {
                m = (m * 10 + (c - '0')) % 97;
            }
        }
        return m;
    }
}
