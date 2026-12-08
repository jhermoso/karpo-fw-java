package io.github.jhermoso.karpo.fw.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class FailuresTest {

    @Test
    void throwsTheFirstWithTheOthersSuppressed() {
        Failures.throwFirst(List.of());
        IllegalStateException a = new IllegalStateException("a");
        IllegalArgumentException b = new IllegalArgumentException("b");
        IllegalStateException c = new IllegalStateException("c");
        assertSame(a, assertThrows(IllegalStateException.class, () -> Failures.throwFirst(List.of(a, b, a, c))));
        assertEquals(List.of(b, c), List.of(a.getSuppressed()));
        assertSame(b, assertThrows(IllegalArgumentException.class, () -> Failures.throwFirst(List.of(b))));
        assertEquals(0, b.getSuppressed().length);
    }
}
