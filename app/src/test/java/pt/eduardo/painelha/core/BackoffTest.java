package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BackoffTest {
    @Test
    public void doublesUpToSixtySeconds() {
        long[] expected = {2000, 4000, 8000, 16000, 32000, 60000};
        for (int i = 0; i < expected.length; i++) {
            assertEquals("tentativa " + i, expected[i], Backoff.delayMillis(i));
        }
        assertEquals(60000, Backoff.delayMillis(10));
        assertEquals(60000, Backoff.delayMillis(1000));
    }
}
