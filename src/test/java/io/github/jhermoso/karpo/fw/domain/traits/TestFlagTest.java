package io.github.jhermoso.karpo.fw.domain.traits;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TestFlagTest {

    @Test
    void testFlag() {
        Contract c = Samples.contract();
        TestMarked marked = c;
        assertFalse(marked.isTest(), "a new flag is real data");
        c.testFlag.markAsTest();
        assertTrue(marked.isTest());
        assertFalse(TestFlag.restored(false).isTest());
        assertTrue(TestFlag.restored(true).isTest());
        c.testFlag.setTest(false);
        assertFalse(c.isTest(), "setTest(false)");
        c.testFlag.setTest(true);
        assertTrue(c.isTest(), "setTest(true)");
    }

    @Test
    void unmarkAsTestMakesItRealDataAgain() {
        TestFlag flag = TestFlag.restored(true);
        flag.unmarkAsTest();
        assertFalse(flag.isTest());
    }
}
