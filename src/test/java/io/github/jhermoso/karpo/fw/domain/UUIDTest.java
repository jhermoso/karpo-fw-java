package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class UUIDTest {

    @Test
    void formatParseAndVersion() {
        UUID u = UUID.generate();
        assertFalse(u.isZero());
        byte[] b = u.bytes();
        assertEquals(7, (b[6] & 0xFF) >> 4, "version 7");
        assertEquals(2, (b[8] & 0xFF) >> 6, "RFC 9562 variant");

        String s = u.toString();
        String compact = s.substring(0, 8) + s.substring(9, 13) + s.substring(14, 18) + s.substring(19, 23) + s.substring(24);
        for (String form : List.of(s, "{" + s + "}", compact)) {
            assertEquals(u, UUID.parse(form), form);
        }
        assertThrows(InvalidIdentityException.class, () -> UUID.parse("not-a-uuid"));
    }

    @Test
    void isMonotonic() {
        UUID prev = UUID.generate();
        for (int i = 0; i < 10000; i++) {
            UUID next = UUID.generate();
            assertTrue(next.toString().compareTo(prev.toString()) > 0, "uuid " + i + " not increasing");
            prev = next;
        }
    }

    @Test
    void generateCarriesTheCurrentTimeInItsFirst48Bits() {
        long before = System.currentTimeMillis();
        UUID u = UUID.generate();
        long after = System.currentTimeMillis();
        long millis = u.mostSigBits() >>> 16;
        // El reloj del generador nunca retrocede, así que puede ir por delante del sistema, no por detrás.
        assertTrue(millis >= before, "timestamp " + millis + " before " + before);
        assertTrue(millis <= after + 10_000, "timestamp " + millis + " far after " + after);
    }

    @Test
    void generateFromEightThreadsNeverRepeats() throws Exception {
        Set<UUID> seen = ConcurrentHashMap.newKeySet();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> tasks = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                tasks.add(pool.submit(() -> {
                    for (int i = 0; i < 5000; i++) {
                        seen.add(UUID.generate());
                    }
                }));
            }
            for (Future<?> task : tasks) {
                task.get();
            }
        }
        assertEquals(40_000, seen.size());
    }

    @Test
    void sequencerCountsWithinAMillisecondAndNeverGoesBack() {
        UUID.Sequencer seq = new UUID.Sequencer();
        long t = 0x0123_4567_89ABL;
        assertEquals((t << 16) | 0x7000, seq.next(t), "first of a millisecond: counter 0");
        assertEquals((t << 16) | 0x7001, seq.next(t), "same millisecond: counter 1");
        assertEquals((t << 16) | 0x7002, seq.next(t - 5), "clock went back: same millisecond, counter goes on");
        assertEquals(((t + 1) << 16) | 0x7000, seq.next(t + 1), "new millisecond: counter back to 0");
        assertEquals(((t + 1) << 16) | 0x7001, seq.next(t + 1));
    }

    @Test
    void sequencerMovesToTheNextMillisecondWhenTheCounterRunsOut() {
        UUID.Sequencer seq = new UUID.Sequencer();
        long t = 1_000;
        long last = seq.next(t);
        for (int i = 1; i <= 0x0FFF; i++) {
            long next = seq.next(t);
            assertTrue(next > last);
            last = next;
        }
        assertEquals((t << 16) | 0x7FFF, last, "counter 4095 is the last of the millisecond");
        assertEquals(((t + 1) << 16) | 0x7000, seq.next(t), "the 4097th takes the next millisecond");
        assertEquals(((t + 1) << 16) | 0x7001, seq.next(t + 1), "and the real next millisecond goes on counting");
    }

    @Test
    void generateFillsTheLowHalfWithRandomBits() {
        UUID a = UUID.generate();
        UUID b = UUID.generate();
        assertNotEquals(a.leastSigBits(), b.leastSigBits());
        assertNotEquals(0x8000_0000_0000_0000L, a.leastSigBits());
    }

    @Test
    void withVariantSetsTheTwoHighBits() {
        assertEquals(0x8000_0000_0000_0000L, UUID.withVariant(0));
        assertEquals(0xBFFF_FFFF_FFFF_FFFFL, UUID.withVariant(-1));
        assertEquals(0x8000_0000_0000_0001L, UUID.withVariant(0x4000_0000_0000_0001L));
    }

    @Test
    void parseAcceptsUpperCaseAndBraces() {
        UUID u = UUID.parse("0190A5F4-ABCD-7000-8000-00000000000F");
        assertEquals("0190a5f4-abcd-7000-8000-00000000000f", u.toString());
        assertEquals(0x0190A5F4ABCD7000L, u.mostSigBits());
        assertEquals(0x800000000000000FL, u.leastSigBits());
        assertEquals(u, UUID.parse("{0190a5f4abcd70008000-00000000000f".replace("-", "")));
        assertEquals(u, UUID.parse("0190a5f4abcd7000800000000000000f}"));
        assertEquals(UUID.NIL, UUID.parse("00000000-0000-0000-0000-000000000000"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // entrada | lo que Go cita en el mensaje (la cadena en el punto en que falla)
        "not-a-uuid | not-a-uuid",
        "'' | ''",
        "{0190a5f4-zzzz-7000-8000-000000000001} | 0190a5f4zzzz70008000000000000001",
        "{{0190a5f4-abcd-7000-8000-000000000001} | {0190a5f4-abcd-7000-8000-000000000001",
        "0190a5f4-abcd-7000-8000-000000000001}} | 0190a5f4-abcd-7000-8000-000000000001}",
        "0190a5f4+abcd-7000-8000-000000000001 | 0190a5f4+abcd-7000-8000-000000000001",
        "0190a5f4-abcd+7000-8000-000000000001 | 0190a5f4-abcd+7000-8000-000000000001",
        "0190a5f4-abcd-7000+8000-000000000001 | 0190a5f4-abcd-7000+8000-000000000001",
        "0190a5f4-abcd-7000-8000+000000000001 | 0190a5f4-abcd-7000-8000+000000000001",
        "0190a5f4abcd7000800000000000000g | 0190a5f4abcd7000800000000000000g",
        "g190a5f4abcd70008000000000000001 | g190a5f4abcd70008000000000000001",
        "0190a5f4abcd700080000000000000 | 0190a5f4abcd700080000000000000",
        "0190a5f4abcd7000800000000000000001 | 0190a5f4abcd7000800000000000000001",
        "0190a5f4abcd700080000000000000ñ | 0190a5f4abcd700080000000000000ñ",
        "0190a5f4abcd7000800000000000000ñ | 0190a5f4abcd7000800000000000000ñ",
        // 36 bytes con algo que no es ASCII: Go corta por bytes y cita la cadena ya sin guiones.
        "018f4e2a-7b3c-7d1e-8f90-12345689ébc | 018f4e2a7b3c7d1e8f9012345689ébc",
        "018fé2a-7b3c-7d1e-8f90-123456789abc | 018fé2a7b3c7d1e8f90123456789abc",
        "{018fé2a-7b3c-7d1e-8f90-123456789abc} | 018fé2a7b3c7d1e8f90123456789abc",
        // 36 bytes, pero el byte 8 o el 23 no es un guion: la cita tal cual.
        "018f4é2a-7b3c-7d1e-8f90-123456789bc | 018f4é2a-7b3c-7d1e-8f90-123456789bc",
        // 36 caracteres que son 37 bytes, y 31 caracteres que son 32 bytes.
        "018f4e2a-7b3c-7d1e-8f90-123456789abé | 018f4e2a-7b3c-7d1e-8f90-123456789abé",
        "018f4e2a7b3c7d1e8f90123456789aé | 018f4e2a7b3c7d1e8f90123456789aé",
    })
    void parseRejectsMalformedInputQuotingWhatGoQuotes(String input, String quoted) {
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class, () -> UUID.parse(input));
        assertEquals("invalid identity: malformed uuid \"" + quoted + "\"", e.getMessage());
    }

    @Test
    void fromBytesAndBytes() {
        byte[] raw = new byte[16];
        for (int i = 0; i < 16; i++) {
            raw[i] = (byte) (0xF0 + i);
        }
        UUID u = UUID.fromBytes(raw);
        assertEquals("f0f1f2f3-f4f5-f6f7-f8f9-fafbfcfdfeff", u.toString());
        assertArrayEquals(raw, u.bytes());

        byte[] copy = u.bytes();
        copy[0] = 0;
        assertArrayEquals(raw, u.bytes(), "bytes() must not expose internal state");
        raw[0] = 0;
        assertEquals("f0f1f2f3-f4f5-f6f7-f8f9-fafbfcfdfeff", u.toString());

        assertEquals("invalid identity: uuid requires 16 bytes, got 15",
            assertThrows(InvalidIdentityException.class, () -> UUID.fromBytes(new byte[15])).getMessage());
        assertEquals("invalid identity: uuid requires 16 bytes, got 17",
            assertThrows(InvalidIdentityException.class, () -> UUID.fromBytes(new byte[17])).getMessage());
    }

    @Test
    void nilIsZeroAndBaseUuidIsItself() {
        assertTrue(UUID.NIL.isZero());
        assertEquals("00000000-0000-0000-0000-000000000000", UUID.NIL.toString());
        assertFalse(new UUID(0, 1).isZero());
        assertFalse(new UUID(1, 0).isZero());
        UUID u = UUID.generate();
        assertSame(u, u.baseUuid());
        assertNotEquals(u, UUID.generate());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "018f4e2a-7b3c-7d1e-8f90-123456789ab\uD800", // 35 ASCII y un sustituto: 36 bytes si saliera como «?»
        "018f4e2a-7b3c-7d1e-8f90-123456789\uD800", // 33 ASCII y un sustituto: los 36 bytes del análogo de Go
        "\uDC0018f4e2a-7b3c-7d1e-8f90-123456789abc",
        "018f4e2a\uD8007b3c-7d1e-8f90-123456789abc", // en el sitio de un guion
        "018f4e2a7b3c7d1e8f90123456789ab\uD800", // 31 ASCII y un sustituto: 32 bytes si saliera como «?»
        "018f4e2a7b3c7d1e8f90123456789\uDC00", // 29 ASCII y un sustituto: 32 bytes en el análogo de Go
        "018f4e2a-7b3c-7d1e-8f90-123456789a\uDC00\uD800", // par invertido
        "\uD800"})
    void parseRejectsMalformedUtf16QuotingWhatItReceived(String input) {
        // Go no tiene equivalente exacto (divergencia 20): se cita lo recibido, nunca «?».
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class, () -> UUID.parse(input));
        assertEquals("invalid identity: malformed uuid \"" + input + "\"", e.getMessage());
        // Entre llaves, se cita sin ellas.
        InvalidIdentityException braced = assertThrows(InvalidIdentityException.class, () -> UUID.parse("{" + input + "}"));
        assertEquals("invalid identity: malformed uuid \"" + input + "\"", braced.getMessage());
    }

    @Test
    void parseStillCutsWellFormedSupplementaryTextInBytes() {
        // Un par bien formado sigue el camino de Go: 32 ASCII y 😀 (4 bytes) son 36 bytes sin guiones.
        String input = "018f4e2a7b3c7d1e8f90123456789abc😀";
        InvalidIdentityException e = assertThrows(InvalidIdentityException.class, () -> UUID.parse(input));
        assertEquals("invalid identity: malformed uuid \"" + input + "\"", e.getMessage());
    }
}
