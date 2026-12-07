package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Set;

/** Un código de país ISO 3166-1 alfa-2 asignado oficialmente ("ES", "PT"...). */
public record CountryCode(String value) {

    private static final Set<String> COUNTRIES = Vocab.words(
        "AD AE AF AG AI AL AM AO AQ AR AS AT AU AW AX AZ BA BB BD BE BF BG BH BI BJ BL BM BN BO BQ BR BS "
            + "BT BV BW BY BZ CA CC CD CF CG CH CI CK CL CM CN CO CR CU CV CW CX CY CZ DE DJ DK DM DO DZ EC EE EG EH ER ES ET "
            + "FI FJ FK FM FO FR GA GB GD GE GF GG GH GI GL GM GN GP GQ GR GS GT GU GW GY HK HM HN HR HT HU ID IE IL IM IN IO "
            + "IQ IR IS IT JE JM JO JP KE KG KH KI KM KN KP KR KW KY KZ LA LB LC LI LK LR LS LT LU LV LY MA MC MD ME MF MG MH "
            + "MK ML MM MN MO MP MQ MR MS MT MU MV MW MX MY MZ NA NC NE NF NG NI NL NO NP NR NU NZ OM PA PE PF PG PH PK PL PM "
            + "PN PR PS PT PW PY QA RE RO RS RU RW SA SB SC SD SE SG SH SI SJ SK SL SM SN SO SR SS ST SV SX SY SZ TC TD TF TG "
            + "TH TJ TK TL TM TN TO TR TT TV TW TZ UA UG UM US UY UZ VA VC VE VG VI VN VU WF WS YE YT ZA ZM ZW");

    /** España: el país por defecto de muchas reglas de Karpo. */
    public static final CountryCode SPAIN = new CountryCode("ES");

    /** Valida un código ISO 3166-1 alfa-2 (sin distinguir mayúsculas). */
    public CountryCode {
        String c = GoText.toUpper(GoText.trimSpace(value));
        if (!COUNTRIES.contains(c)) {
            throw Vocab.invalid("country", "iso3166", "unknown ISO 3166-1 country " + Vocab.quote(value));
        }
        value = c;
    }

    /** Valida un código ISO 3166-1 alfa-2 (sin distinguir mayúsculas). */
    public static CountryCode of(String s) {
        return new CountryCode(s);
    }

    /** El código. */
    @Override
    public String toString() {
        return value;
    }
}
