package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Collections;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Los algoritmos de dígito de control de los números de identificación nacionales, por clave
 * ("ES_DNI_MOD23", "PT_NIF_MOD11"...). Cada algoritmo recibe un número normalizado (en mayúsculas,
 * sin espacios, guiones, puntos, barras ni signos más).
 */
public final class CheckDigits {

    /** El resultado de {@link #check}. */
    public enum Result {
        /** El número cumple el algoritmo. */
        VALID,
        /** El número no cumple el algoritmo. */
        INVALID,
        /** Nadie ha implementado un algoritmo con esa clave: no debe pasar en silencio. */
        UNKNOWN_KEY
    }

    private static final String DNI_LETTERS = "TRWAGMYFPDXBNJZSQVHLCKE";

    private static final int[] IT_ODD = {1, 0, 5, 7, 9, 13, 15, 17, 19, 21, 2, 4, 18, 20, 11, 3, 6, 8, 12, 14, 16, 10,
        22, 25, 24, 23};

    private static final Map<String, Predicate<String>> ALGORITHMS = algorithms();

    private CheckDigits() {
    }

    private static Map<String, Predicate<String>> algorithms() {
        Map<String, Predicate<String>> m = new TreeMap<>();
        m.put("ES_DNI_MOD23", n -> esDni(n).isEmpty());
        m.put("ES_NIE_MOD23", n -> esNie(n).isEmpty());
        m.put("ES_CIF", n -> esCif(n).isEmpty());
        m.put("ES_NIF", n -> esNif(n).isEmpty());
        m.put("ES_NSS_MOD97", n -> esNss(n).isEmpty());
        m.put("PT_NIF_MOD11", CheckDigits::ptNif);
        m.put("IT_CF", CheckDigits::itCodiceFiscale);
        m.put("FR_SPI_MOD511", CheckDigits::frSpi);
        m.put("DE_IDNR", CheckDigits::deIdNr);
        m.put("NL_BSN_MOD11", CheckDigits::nlBsn);
        m.put("BE_NN_MOD97", CheckDigits::beNn);
        m.put("EL_AFM_MOD11", CheckDigits::elAfm);
        m.put("HR_OIB_ISO7064", n -> n.length() == 11 && Vocab.digits(n) && iso7064Mod1110(n));
        return Collections.unmodifiableMap(m);
    }

    /** Las claves de algoritmo conocidas, en orden alfabético. */
    public static SortedSet<String> keys() {
        return Collections.unmodifiableSortedSet(new TreeSet<>(ALGORITHMS.keySet()));
    }

    /** Valida el número, que se normaliza antes, con el algoritmo de esa clave. */
    public static Result check(String key, String number) {
        Predicate<String> algorithm = ALGORITHMS.get(key);
        if (algorithm == null) {
            return Result.UNKNOWN_KEY;
        }
        return algorithm.test(Vocab.bytes(normalizeDocumentNumber(number))) ? Result.VALID : Result.INVALID;
    }

    /**
     * Pasa a mayúsculas un número de documento y le quita espacios, guiones, puntos, barras y
     * signos más.
     */
    public static String normalizeDocumentNumber(String s) {
        return GoText.toUpper(remove(GoText.trimSpace(s), " -./+"));
    }

    /** Quita de s los caracteres de la lista. */
    static String remove(String s, String chars) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (chars.indexOf(c) < 0) {
                b.append(c);
            }
        }
        return b.toString();
    }

    // Los algoritmos reciben la vista por bytes del número (Vocab.bytes): las longitudes y los
    // cortes son los de Go. Los españoles devuelven el mensaje de error ("" = válido), porque
    // son también las reglas de documento de España.

    private static char dniLetter(int n) {
        return DNI_LETTERS.charAt(n % 23);
    }

    static String esDni(String n) {
        if (n.length() != 9 || !Vocab.digits(n.substring(0, 8))) {
            return "DNI must be 8 digits and a letter";
        }
        if (n.charAt(8) != dniLetter(Integer.parseInt(n.substring(0, 8)))) {
            return "DNI check letter does not match";
        }
        return "";
    }

    static String esNie(String n) {
        if (n.length() != 9 || "XYZ".indexOf(n.charAt(0)) < 0 || !Vocab.digits(n.substring(1, 8))) {
            return "NIE must be X/Y/Z, 7 digits and a letter";
        }
        int num = Integer.parseInt("XYZ".indexOf(n.charAt(0)) + n.substring(1, 8));
        if (n.charAt(8) != dniLetter(num)) {
            return "NIE check letter does not match";
        }
        return "";
    }

    /**
     * El NIF de las personas jurídicas: letra + 7 dígitos + control (dígito o letra de
     * "JABCDEFGHI"). P, Q, R, S, N, W exigen letra; A, B, E, H exigen dígito.
     */
    static String esCif(String n) {
        if (n.length() != 9 || "ABCDEFGHJNPQRSUVW".indexOf(n.charAt(0)) < 0 || !Vocab.digits(n.substring(1, 8))) {
            return "CIF must be an entity letter, 7 digits and a check character";
        }
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            int d = n.charAt(1 + i) - '0';
            if (i % 2 == 0) { // las posiciones impares (1.ª, 3.ª...) se doblan
                d *= 2;
                d = d / 10 + d % 10;
            }
            sum += d;
        }
        int control = (10 - sum % 10) % 10;
        char letter = "JABCDEFGHI".charAt(control);
        char digit = (char) ('0' + control);
        if ("PQRSNW".indexOf(n.charAt(0)) >= 0) {
            if (n.charAt(8) != letter) {
                return "CIF check character must be the letter " + letter;
            }
        } else if ("ABEH".indexOf(n.charAt(0)) >= 0) {
            if (n.charAt(8) != digit) {
                return "CIF check character must be the digit " + digit;
            }
        } else if (n.charAt(8) != letter && n.charAt(8) != digit) {
            return "CIF check character does not match";
        }
        return "";
    }

    /** Cualquier identificador fiscal español: DNI, NIE, CIF o NIF K/L/M (K/L/M + 7 dígitos + letra del DNI). */
    static String esNif(String n) {
        if (n.length() != 9) {
            return "NIF must have 9 characters";
        }
        char c = n.charAt(0);
        if (c >= '0' && c <= '9') {
            return esDni(n);
        }
        if (c == 'X' || c == 'Y' || c == 'Z') {
            return esNie(n);
        }
        if (c == 'K' || c == 'L' || c == 'M') {
            if (!Vocab.digits(n.substring(1, 8))) {
                return "NIF K/L/M must be followed by 7 digits and a letter";
            }
            if (n.charAt(8) != dniLetter(Integer.parseInt(n.substring(1, 8)))) {
                return "NIF check letter does not match";
            }
            return "";
        }
        return esCif(n);
    }

    /**
     * El número de la Seguridad Social español: provincia (2) + número (8) + control (2), control =
     * valor módulo 97, donde valor = provincia·10^7 + número cuando número < 10^7 y, si no, la
     * concatenación provincia‖número.
     */
    static String esNss(String n) {
        if (n.length() != 12 || !Vocab.digits(n)) {
            return "NSS must have 12 digits";
        }
        long province = Long.parseLong(n.substring(0, 2));
        long number = Long.parseLong(n.substring(2, 10));
        long control = Long.parseLong(n.substring(10));
        long value = province * 100_000_000 + number;
        if (number < 10_000_000) {
            value = province * 10_000_000 + number;
        }
        if (value % 97 != control) {
            return "NSS control digits do not match";
        }
        return "";
    }

    /** NIF portugués: 9 dígitos, pesos 9..2, módulo 11. */
    private static boolean ptNif(String n) {
        if (n.length() != 9 || !Vocab.digits(n) || n.charAt(0) == '0') {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 8; i++) {
            sum += (9 - i) * (n.charAt(i) - '0');
        }
        return n.charAt(8) - '0' == (11 - sum % 11) % 11 % 10;
    }

    /** Código fiscal italiano: 16 caracteres, tablas de impares/pares, módulo 26. */
    private static boolean itCodiceFiscale(String n) {
        if (n.length() != 16 || !Vocab.alnum(n)) {
            return false;
        }
        int code = 0;
        for (int i = 0; i < 15; i++) {
            char c = n.charAt(i);
            int v = c >= '0' && c <= '9' ? c - '0' : c - 'A';
            code += i % 2 == 0 ? IT_ODD[v] : v;
        }
        return n.charAt(15) == (char) ('A' + code % 26);
    }

    /** Número fiscal francés: 13 dígitos, los 10 primeros módulo 511 = los 3 últimos. */
    private static boolean frSpi(String n) {
        return n.length() == 13 && Vocab.digits(n) && n.charAt(0) <= '3'
            && Long.parseLong(n.substring(0, 10)) % 511 == Long.parseLong(n.substring(10));
    }

    /**
     * Identificador fiscal alemán: 11 dígitos; en los 10 primeros se repite exactamente un dígito
     * (2 o 3 veces) y se cumple ISO 7064 MOD 11,10.
     */
    private static boolean deIdNr(String n) {
        if (n.length() != 11 || !Vocab.digits(n) || n.charAt(0) == '0') {
            return false;
        }
        int[] counts = new int[10];
        for (int i = 0; i < 10; i++) {
            counts[n.charAt(i) - '0']++;
        }
        int repeated = 0;
        int times = 0;
        for (int c : counts) {
            if (c > 1) {
                repeated++;
                times = c;
            }
        }
        return repeated == 1 && (times == 2 || times == 3) && iso7064Mod1110(n);
    }

    /** Número de ciudadano neerlandés: 9 dígitos, «prueba del 11» con el último peso -1. */
    private static boolean nlBsn(String n) {
        if (n.length() != 9 || !Vocab.digits(n) || Long.parseLong(n) == 0) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 8; i++) {
            sum += (9 - i) * (n.charAt(i) - '0');
        }
        return (sum - (n.charAt(8) - '0')) % 11 == 0;
    }

    /**
     * Número nacional belga: 11 dígitos, 97 - (los 9 primeros módulo 97) = los 2 últimos, con el
     * prefijo "2" para los nacidos desde 2000.
     */
    private static boolean beNn(String n) {
        if (n.length() != 11 || !Vocab.digits(n) || Long.parseLong(n) == 0) {
            return false;
        }
        long check = Long.parseLong(n.substring(9));
        return 97 - Long.parseLong(n.substring(0, 9)) % 97 == check
            || 97 - Long.parseLong("2" + n.substring(0, 9)) % 97 == check;
    }

    /** Número fiscal griego: 9 dígitos, suma de d_i · 2^(8-i) módulo 11 módulo 10. */
    private static boolean elAfm(String n) {
        if (n.length() != 9 || !Vocab.digits(n)) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 8; i++) {
            sum = sum * 2 + (n.charAt(i) - '0');
        }
        return n.charAt(8) - '0' == sum * 2 % 11 % 10;
    }

    /** ISO 7064 MOD 11,10 sobre todos los dígitos (OIB croata, IdNr alemán). */
    private static boolean iso7064Mod1110(String n) {
        int check = 5;
        for (int i = 0; i < n.length(); i++) {
            int c = check == 0 ? 10 : check;
            check = (c * 2 % 11 + (n.charAt(i) - '0')) % 10;
        }
        return check == 1;
    }
}
