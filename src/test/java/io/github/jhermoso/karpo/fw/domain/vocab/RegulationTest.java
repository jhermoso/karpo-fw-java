package io.github.jhermoso.karpo.fw.domain.vocab;

import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertInvalid;
import static io.github.jhermoso.karpo.fw.domain.vocab.Invalid.assertValidation;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RegulationTest {

    private static final CountryCode PT = CountryCode.of("PT");
    private static final RegionCode MD = RegionCode.of("es-md");
    private static final RegionCode CT = RegionCode.of("ES-CT");

    @Test
    void regionAndRegulation() {
        assertEquals("ES-MD", MD.toString());
        assertEquals(CountryCode.SPAIN, MD.country());
        for (String bad : List.of("ES", "XX-01", "ES-TOOLONG", "ES-M!")) {
            assertValidation(() -> RegionCode.of(bad));
        }
        RegulationSource src = RegulationSource.of(Name.of("Ley 37/1992 del IVA"), List.of(CountryCode.SPAIN),
            List.of(MD), false, Optional.empty());
        assertTrue(src.appliesIn(CountryCode.SPAIN));
        assertTrue(src.appliesInRegion(MD));
        assertFalse(src.appliesInRegion(CT));

        assertValidation(() -> RegulationSource.of(Name.of("Política interna"), List.of(), List.of(), true,
            Optional.empty()));
        assertValidation(() -> RegulationSource.of(Name.of("x"), List.of(PT), List.of(MD), false, Optional.empty()));
    }

    @Test
    void regionCode() {
        assertEquals("ES-MD", MD.value());
        assertEquals("PT-11", RegionCode.of(" pt-11 ").value());
        assertEquals("ES-ABC", new RegionCode("es-abc").value());
        assertEquals("ES-A", RegionCode.of("ES-A").value());
        assertEquals(PT, RegionCode.of("PT-11").country());

        for (String bad : List.of("ES", "", "ES-", "ES-TOOLONG", "ES-ABCD", "ES-M!", "ES-M-D", "ES-ñ", "ES-m d")) {
            assertInvalid("region", "iso3166_2", "invalid ISO 3166-2 region \"" + bad + "\"", () -> RegionCode.of(bad));
        }
        for (String bad : List.of("XX-01", "-01", "ESP-01", " e-md")) {
            assertInvalid("region", "iso3166_2", "invalid country in region \"" + bad + "\"", () -> RegionCode.of(bad));
        }
        assertThrows(NullPointerException.class, () -> RegionCode.of(null));
    }

    /**
     * Divergencia 18 de docs/correspondencias.md. Las dos implementaciones aceptan un espacio antes
     * del guion y lo conservan en el valor, pero Go deja ese espacio en el país de la región y Java
     * no: de ahí salen los tres resultados distintos que fija esta prueba.
     */
    @Test
    void regionWithSpaceBeforeTheDashBelongsToItsCountry() {
        RegionCode spaced = RegionCode.of("ES -MD");
        assertEquals("ES -MD", spaced.value());
        assertEquals("ES -MD", RegionCode.of(" es -md ").value());
        // Go: Country() es "ES ", que no iguala a ningún país.
        assertEquals(CountryCode.SPAIN, spaced.country());
        // Rareza común a las dos implementaciones: no es la misma región que "ES-MD".
        assertNotEquals(MD, spaced);

        Name name = Name.of("Ley 37/1992 del IVA");
        // Go lo rechaza con regions/scope; Java lo acepta.
        RegulationSource listed = RegulationSource.of(name, List.of(CountryCode.SPAIN), List.of(spaced), false,
            Optional.empty());
        assertTrue(listed.appliesInRegion(spaced));
        assertFalse(listed.appliesInRegion(MD));
        // Sin regiones listadas decide el país: Go da falso para España; Java, verdadero.
        RegulationSource spain = RegulationSource.of(name, List.of(CountryCode.SPAIN), List.of(), false,
            Optional.empty());
        assertTrue(spain.appliesInRegion(spaced));
        RegulationSource portugal = RegulationSource.of(name, List.of(PT), List.of(), false, Optional.empty());
        assertFalse(portugal.appliesInRegion(spaced));
        // El país sigue mandando: la misma región fuera de los países listados se rechaza.
        assertInvalid("regions", "scope", "region ES -MD is outside the listed countries",
            () -> RegulationSource.of(name, List.of(PT), List.of(spaced), false, Optional.empty()));
    }

    @Test
    void regulationSourceErrorCodes() {
        Name name = Name.of("Circular 4/2017");
        assertInvalid("name", "required", "regulation source name is required",
            () -> RegulationSource.of(null, List.of(), List.of(), false, Optional.empty()));
        assertInvalid("justification", "required", "an internal policy must be justified",
            () -> RegulationSource.of(name, List.of(), List.of(), true, Optional.empty()));
        assertInvalid("regions", "scope", "region ES-MD is outside the listed countries",
            () -> RegulationSource.of(name, List.of(PT), List.of(RegionCode.of("PT-11"), MD), false, Optional.empty()));
        // El nombre se mira antes que la justificación.
        assertInvalid("name", "required", "regulation source name is required",
            () -> RegulationSource.of(null, List.of(), List.of(), true, Optional.empty()));
        assertThrows(NullPointerException.class,
            () -> RegulationSource.of(name, null, List.of(), false, Optional.empty()));
        assertThrows(NullPointerException.class,
            () -> RegulationSource.of(name, List.of(), null, false, Optional.empty()));
        assertThrows(NullPointerException.class, () -> RegulationSource.of(name, List.of(), List.of(), false, null));
        assertThrows(NullPointerException.class,
            () -> new RegulationSource(name, null, List.of(), List.of(), false, Optional.empty()));
    }

    @Test
    void regulationSourceScope() {
        Name name = Name.of("Política de descuentos");
        Description why = Description.of("Acordada en comité");
        RegulationSource policy = RegulationSource.of(name, List.of(), List.of(), true, Optional.of(why));
        assertTrue(policy.internalPolicy());
        assertEquals(Optional.of(why), policy.justification());
        assertEquals(Optional.empty(), policy.description());
        assertEquals(name, policy.name());
        // Sin países se aplica en todas partes, y sin regiones decide el país.
        assertTrue(policy.appliesIn(PT));
        assertTrue(policy.appliesInRegion(MD));

        RegulationSource spain = RegulationSource.of(name, List.of(CountryCode.SPAIN), List.of(), false, Optional.empty());
        assertFalse(spain.internalPolicy());
        assertTrue(spain.appliesIn(CountryCode.SPAIN));
        assertFalse(spain.appliesIn(PT));
        assertTrue(spain.appliesInRegion(MD));
        assertFalse(spain.appliesInRegion(RegionCode.of("PT-11")));

        // Regiones sin países: valen las que sean, y sólo ellas.
        RegulationSource onlyRegions = RegulationSource.of(name, List.of(), List.of(MD), false, Optional.empty());
        assertTrue(onlyRegions.appliesInRegion(MD));
        assertFalse(onlyRegions.appliesInRegion(CT));
        assertTrue(onlyRegions.appliesIn(PT));
    }

    @Test
    void regulationSourceWithDescriptionAndCopies() {
        Name name = Name.of("Ley 37/1992 del IVA");
        List<CountryCode> countries = new ArrayList<>(List.of(CountryCode.SPAIN));
        List<RegionCode> regions = new ArrayList<>(List.of(MD));
        RegulationSource src = RegulationSource.of(name, countries, regions, false, Optional.empty());
        countries.clear();
        regions.clear();
        assertEquals(List.of(CountryCode.SPAIN), src.countries());
        assertEquals(List.of(MD), src.regions());
        assertThrows(UnsupportedOperationException.class, () -> src.countries().add(PT));
        assertThrows(UnsupportedOperationException.class, () -> src.regions().add(CT));

        Description d = Description.of("Impuesto sobre el valor añadido");
        RegulationSource described = src.withDescription(d);
        assertEquals(Optional.of(d), described.description());
        assertEquals(Optional.empty(), src.description(), "withDescription returns a new value");
        assertEquals(new RegulationSource(name, Optional.of(d), List.of(CountryCode.SPAIN), List.of(MD), false,
            Optional.empty()), described);
        assertThrows(NullPointerException.class, () -> src.withDescription(null));
    }
}
