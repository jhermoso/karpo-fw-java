package io.github.jhermoso.karpo.fw.domain.approval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StatusTest {

    @Test
    void textsAreTheOnesOfGo() {
        assertEquals("pending", Status.PENDING.text());
        assertEquals("approved", Status.APPROVED.text());
        assertEquals("rejected", Status.REJECTED.text());
        assertEquals("cancelled", Status.CANCELLED.text());
        assertEquals("cancelled", Status.CANCELLED.toString());
    }

    @Test
    void onlyPendingIsNotFinal() {
        assertFalse(Status.PENDING.isFinal());
        assertTrue(Status.APPROVED.isFinal());
        assertTrue(Status.REJECTED.isFinal());
        assertTrue(Status.CANCELLED.isFinal());
    }

    @Test
    void parse() {
        for (Status s : Status.values()) {
            assertEquals(s, Status.parse(s.text()));
        }
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Status.parse("PENDING"));
        assertEquals("unknown approval status: PENDING", e.getMessage());
        assertThrows(NullPointerException.class, () -> Status.parse(null));
    }
}
