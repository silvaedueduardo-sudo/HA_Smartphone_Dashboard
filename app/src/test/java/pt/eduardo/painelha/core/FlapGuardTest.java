package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FlapGuardTest {

    @Test
    public void normalUseDoesNotTrip() {
        FlapGuard g = new FlapGuard(6, 30_000, 600_000);
        for (int i = 0; i < 6; i++) {
            g.onScreenChange(i * 10_000L);
        }
        assertFalse(g.tripped(60_000));
    }

    @Test
    public void rapidChangesTrip() {
        FlapGuard g = new FlapGuard(6, 30_000, 600_000);
        for (int i = 0; i < 7; i++) {
            g.onScreenChange(i * 300L);
        }
        assertTrue(g.tripped(2_000));
    }

    @Test
    public void recoversAfterCooldown() {
        FlapGuard g = new FlapGuard(6, 30_000, 600_000);
        for (int i = 0; i < 7; i++) {
            g.onScreenChange(i * 300L);
        }
        assertTrue(g.tripped(599_000));
        assertFalse(g.tripped(602_000));
    }
}
