package pt.eduardo.painelha.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BurnInShifterTest {

    @Test
    public void staysWithinBounds() {
        for (int s = 0; s < 1000; s++) {
            int[] o = BurnInShifter.offsetFor(s, 8);
            assertTrue(Math.abs(o[0]) <= 8 && Math.abs(o[1]) <= 8);
        }
    }

    @Test
    public void smallSteps() {
        int[] prev = BurnInShifter.offsetFor(0, 8);
        for (int s = 1; s < 1000; s++) {
            int[] o = BurnInShifter.offsetFor(s, 8);
            assertTrue("passo " + s, Math.abs(o[0] - prev[0]) <= 2 && Math.abs(o[1] - prev[1]) <= 2);
            prev = o;
        }
    }

    @Test
    public void cycles() {
        assertArrayEquals(new int[] {0, 0}, BurnInShifter.offsetFor(0, 8));
        int p = BurnInShifter.period(8);
        assertTrue(p > 1);
        for (int s = 0; s <= 100; s++) {
            assertArrayEquals(BurnInShifter.offsetFor(s, 8), BurnInShifter.offsetFor(s + p, 8));
        }
    }

    @Test
    public void movesAwayFromCentre() {
        boolean moved = false;
        for (int s = 0; s < BurnInShifter.period(8); s++) {
            int[] o = BurnInShifter.offsetFor(s, 8);
            if (o[0] != 0 && o[1] != 0) moved = true;
        }
        assertTrue(moved);
    }

    @Test
    public void zeroMax() {
        for (int s = 0; s < 50; s++) {
            assertArrayEquals(new int[] {0, 0}, BurnInShifter.offsetFor(s, 0));
        }
    }
}
