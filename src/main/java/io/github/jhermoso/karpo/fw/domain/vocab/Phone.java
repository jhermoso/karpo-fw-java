package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Set;

/**
 * Un número de teléfono en forma E.164 ("+34600111222"). El prefijo telefónico de país se
 * identifica con la tabla de asignaciones E.164 de la UIT-T, que está libre de prefijos, así que
 * nunca se adivina de forma voraz.
 */
public final class Phone {

    /** Los prefijos telefónicos de país asignados por la UIT-T E.164 (el conjunto está libre de prefijos). */
    private static final Set<String> CALLING_CODES = Vocab.words(
        "1 7 20 27 30 31 32 33 34 36 39 40 41 43 44 45 46 47 48 49 51 52 53 54 55 56 57 58 60 61 62 63 64 65 "
            + "66 81 82 84 86 90 91 92 93 94 95 98 211 212 213 216 218 220 221 222 223 224 225 226 227 228 229 230 231 232 "
            + "233 234 235 236 237 238 239 240 241 242 243 244 245 246 247 248 249 250 251 252 253 254 255 256 257 258 260 "
            + "261 262 263 264 265 266 267 268 269 290 291 297 298 299 350 351 352 353 354 355 356 357 358 359 370 371 372 "
            + "373 374 375 376 377 378 379 380 381 382 383 385 386 387 389 420 421 423 500 501 502 503 504 505 506 507 508 "
            + "509 590 591 592 593 594 595 596 597 598 599 670 672 673 674 675 676 677 678 679 680 681 682 683 685 686 687 "
            + "688 689 690 691 692 800 808 850 852 853 855 856 870 878 880 881 882 883 886 888 960 961 962 963 964 965 966 "
            + "967 968 970 971 972 973 974 975 976 977 979 992 993 994 995 996 998");

    private final String callingCode;
    private final String national;

    private Phone(String callingCode, String national) {
        this.callingCode = callingCode;
        this.national = national;
    }

    /**
     * Analiza un número internacional: "+" o "00" seguido del prefijo de país y del número
     * nacional; los espacios, puntos, guiones y paréntesis se ignoran.
     */
    public static Phone of(String s) {
        return parse(s, "");
    }

    /**
     * Analiza un número que puede omitir el prefijo internacional, en cuyo caso se supone
     * defaultCallingCode (p. ej. "34").
     */
    public static Phone of(String s, String defaultCallingCode) {
        if (!CALLING_CODES.contains(defaultCallingCode)) {
            throw Vocab.invalid("phone", "calling_code", "unknown calling code " + Vocab.quote(defaultCallingCode));
        }
        return parse(s, defaultCallingCode);
    }

    private static Phone parse(String raw, String def) {
        String s = GoText.trimSpace(raw);
        if (s.isEmpty()) {
            throw Vocab.invalid("phone", "required", "phone number is required");
        }
        boolean international = false;
        if (s.startsWith("+")) {
            international = true;
            s = s.substring(1);
        } else if (s.startsWith("00")) {
            international = true;
            s = s.substring(2);
        }
        StringBuilder digits = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else if (c != ' ' && c != '.' && c != '-' && c != '(' && c != ')') {
                throw Vocab.invalid("phone", "format", "invalid character in phone number " + Vocab.quote(raw));
            }
        }
        String d = digits.toString();

        String cc = def;
        if (international) {
            cc = "";
            for (int n = 1; n <= 3 && n <= d.length(); n++) {
                if (CALLING_CODES.contains(d.substring(0, n))) {
                    cc = d.substring(0, n);
                    break;
                }
            }
            if (cc.isEmpty()) {
                throw Vocab.invalid("phone", "calling_code", "unknown country calling code in " + Vocab.quote(raw));
            }
            d = d.substring(cc.length());
        } else if (def.isEmpty()) {
            throw Vocab.invalid("phone", "format", "international prefix (+ or 00) required in " + Vocab.quote(raw));
        }
        if (d.length() < 4 || cc.length() + d.length() > 15) {
            throw Vocab.invalid("phone", "length", "invalid phone number length in " + Vocab.quote(raw));
        }
        return new Phone(cc, d);
    }

    /** El prefijo telefónico de país ("34"). */
    public String callingCode() {
        return callingCode;
    }

    /** El número nacional significativo ("600111222"). */
    public String nationalNumber() {
        return national;
    }

    /** Devuelve "+34 600111222". */
    public String formatted() {
        return "+" + callingCode + " " + national;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Phone other && callingCode.equals(other.callingCode) && national.equals(other.national);
    }

    @Override
    public int hashCode() {
        return 31 * callingCode.hashCode() + national.hashCode();
    }

    /** La forma E.164 ("+34600111222"). */
    @Override
    public String toString() {
        return "+" + callingCode + national;
    }
}
