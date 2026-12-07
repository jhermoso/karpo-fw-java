package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Optional;

/**
 * Una dirección de correo electrónico, normalizada a minúsculas. {@link #localPart} y
 * {@link #domain} se derivan del valor normalizado.
 *
 * <p>Sólo se admite una dirección simple ("user@example.com"): los nombres para mostrar, las
 * comillas y los comentarios se rechazan.
 */
public record Email(String value) {

    /** La longitud máxima de una dirección, en caracteres. */
    public static final int MAX_LENGTH = 254;

    /** Valida y normaliza una dirección. */
    public Email {
        String s = GoText.trimSpace(value);
        if (s.isEmpty()) {
            throw Vocab.invalid("email", "required", "e-mail is required");
        }
        if (GoText.runeCount(s) > MAX_LENGTH) {
            throw Vocab.invalid("email", "length", "e-mail must have at most 254 characters");
        }
        Optional<String> address = MailAddrSpec.parseAddress(s);
        if (address.isEmpty() || !address.get().equals(s)) {
            throw Vocab.invalid("email", "format", "invalid e-mail " + Vocab.quote(s));
        }
        int at = s.lastIndexOf('@');
        if (GoText.utf8Length(s.substring(0, at)) > 64 || !validDomain(s.substring(at + 1))) {
            throw Vocab.invalid("email", "format", "invalid e-mail " + Vocab.quote(s));
        }
        value = GoText.toLower(s);
    }

    /** Valida y normaliza una dirección. */
    public static Email of(String s) {
        return new Email(s);
    }

    /** Dos etiquetas o más, ninguna vacía, de más de 63 bytes ni con guion inicial o final. */
    private static boolean validDomain(String d) {
        String[] labels = d.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }
        for (String l : labels) {
            if (l.isEmpty() || GoText.utf8Length(l) > 63 || l.startsWith("-") || l.endsWith("-")) {
                return false;
            }
        }
        return true;
    }

    /** La parte anterior a '@'. */
    public String localPart() {
        return value.substring(0, value.lastIndexOf('@'));
    }

    /** La parte posterior a '@'. */
    public String domain() {
        return value.substring(value.lastIndexOf('@') + 1);
    }

    /** La dirección normalizada. */
    @Override
    public String toString() {
        return value;
    }
}
