package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.Set;

/** Un código alfabético de moneda ISO 4217 en vigor ("EUR", "USD"...). */
public record CurrencyCode(String value) {

    /** Los códigos ISO 4217 en vigor (sin fondos ni metales preciosos). */
    private static final Set<String> CURRENCIES = Vocab.words(
        "AED AFN ALL AMD ANG AOA ARS AUD AWG AZN BAM BBD BDT BGN BHD BIF BMD BND BOB BRL BSD BTN BWP BYN BZD "
            + "CAD CDF CHF CLF CLP CNY COP CRC CUP CVE CZK DJF DKK DOP DZD EGP ERN ETB EUR FJD FKP GBP GEL GHS GIP GMD GNF GTQ "
            + "GYD HKD HNL HTG HUF IDR ILS INR IQD IRR ISK JMD JOD JPY KES KGS KHR KMF KPW KRW KWD KYD KZT LAK LBP LKR LRD LSL "
            + "LYD MAD MDL MGA MKD MMK MNT MOP MRU MUR MVR MWK MXN MYR MZN NAD NGN NIO NOK NPR NZD OMR PAB PEN PGK PHP PKR PLN "
            + "PYG QAR RON RSD RUB RWF SAR SBD SCR SDG SEK SGD SHP SLE SOS SRD SSP STN SVC SYP SZL THB TJS TMT TND TOP TRY TTD "
            + "TWD TZS UAH UGX USD UYU UYW UZS VED VES VND VUV WST XAF XCD XCG XOF XPF YER ZAR ZMW ZWG");

    /** Las monedas cuya unidad menor no es de 2 decimales. */
    private static final Set<String> THREE_DECIMALS = Vocab.words("BHD IQD JOD KWD LYD OMR TND");
    private static final Set<String> FOUR_DECIMALS = Vocab.words("CLF UYW");
    private static final Set<String> NO_DECIMALS = Vocab.words(
        "BIF CLP DJF GNF ISK JPY KMF KRW PYG RWF UGX VND VUV XAF XOF XPF");

    public static final CurrencyCode EUR = new CurrencyCode("EUR");
    public static final CurrencyCode USD = new CurrencyCode("USD");
    public static final CurrencyCode GBP = new CurrencyCode("GBP");

    /** Valida un código ISO 4217 (sin distinguir mayúsculas). */
    public CurrencyCode {
        String c = GoText.toUpper(GoText.trimSpace(value));
        if (!CURRENCIES.contains(c)) {
            throw Vocab.invalid("currency", "iso4217", "unknown ISO 4217 currency " + Vocab.quote(value));
        }
        value = c;
    }

    /** Valida un código ISO 4217 (sin distinguir mayúsculas). */
    public static CurrencyCode of(String s) {
        return new CurrencyCode(s);
    }

    /** El número de decimales de la moneda (2 para EUR, 0 para JPY...). */
    public int minorUnits() {
        if (THREE_DECIMALS.contains(value)) {
            return 3;
        }
        if (FOUR_DECIMALS.contains(value)) {
            return 4;
        }
        if (NO_DECIMALS.contains(value)) {
            return 0;
        }
        return 2;
    }

    /** El código. */
    @Override
    public String toString() {
        return value;
    }
}
