package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CountryAndCurrencyTest {

    @Test
    void countryAndCurrency() {
        assertEquals(CountryCode.SPAIN, CountryCode.of("es"));
        assertValidation(() -> CountryCode.of("XX"));
        assertEquals(0, CurrencyCode.of("jpy").minorUnits());
        assertEquals(2, CurrencyCode.EUR.minorUnits());
        assertEquals(3, CurrencyCode.of("KWD").minorUnits());
        assertValidation(() -> CurrencyCode.of("ABC"));
    }

    @Test
    void countryCode() {
        assertEquals("ES", CountryCode.SPAIN.value());
        assertEquals("PT", CountryCode.of("  pt ").toString());
        assertEquals("ZW", new CountryCode("zw").value());
        assertInvalid("country", "iso3166", "unknown ISO 3166-1 country \"XX\"", () -> CountryCode.of("XX"));
        // El mensaje cita la entrada tal como llegó.
        assertInvalid("country", "iso3166", "unknown ISO 3166-1 country \" xx \"", () -> CountryCode.of(" xx "));
        assertInvalid("country", "iso3166", "unknown ISO 3166-1 country \"\"", () -> CountryCode.of(""));
        assertInvalid("country", "iso3166", "unknown ISO 3166-1 country \"ESP\"", () -> CountryCode.of("ESP"));
        // Con región turca «i».toUpperCase() daría «İ»; aquí no.
        assertEquals("IT", CountryCode.of("it").value());
        assertThrows(NullPointerException.class, () -> CountryCode.of(null));
    }

    @Test
    void currencyCode() {
        assertEquals("EUR", CurrencyCode.EUR.value());
        assertEquals("USD", CurrencyCode.USD.toString());
        assertEquals("GBP", CurrencyCode.GBP.value());
        assertEquals(CurrencyCode.EUR, CurrencyCode.of(" eur "));
        assertEquals("INR", new CurrencyCode("inr").value());
        assertInvalid("currency", "iso4217", "unknown ISO 4217 currency \"ABC\"", () -> CurrencyCode.of("ABC"));
        assertInvalid("currency", "iso4217", "unknown ISO 4217 currency \" abc\"", () -> CurrencyCode.of(" abc"));
        assertInvalid("currency", "iso4217", "unknown ISO 4217 currency \"\"", () -> CurrencyCode.of(""));
        assertThrows(NullPointerException.class, () -> CurrencyCode.of(null));
    }

    @Test
    void minorUnits() {
        for (String c : "BHD IQD JOD KWD LYD OMR TND".split(" ")) {
            assertEquals(3, CurrencyCode.of(c).minorUnits(), c);
        }
        for (String c : "CLF UYW".split(" ")) {
            assertEquals(4, CurrencyCode.of(c).minorUnits(), c);
        }
        for (String c : "BIF CLP DJF GNF ISK JPY KMF KRW PYG RWF UGX VND VUV XAF XOF XPF".split(" ")) {
            assertEquals(0, CurrencyCode.of(c).minorUnits(), c);
        }
        for (String c : "EUR USD GBP CHF MXN".split(" ")) {
            assertEquals(2, CurrencyCode.of(c).minorUnits(), c);
        }
    }
}
