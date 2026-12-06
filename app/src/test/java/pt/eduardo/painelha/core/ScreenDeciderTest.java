package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ScreenDeciderTest {
    private static final ScreenMode AUTO = ScreenMode.AUTO;

    @Test
    public void forcedModesWin() {
        assertTrue(ScreenDecider.shouldBeOn(ScreenMode.ON, true, true, null, true));
        assertFalse(ScreenDecider.shouldBeOn(ScreenMode.OFF, false, false, Boolean.TRUE, false));
    }

    @Test
    public void coverWinsOverUser() {
        assertFalse(ScreenDecider.shouldBeOn(AUTO, false, true, Boolean.TRUE, false));
    }

    @Test
    public void userOverride() {
        assertFalse(ScreenDecider.shouldBeOn(AUTO, false, false, Boolean.FALSE, false));
        assertTrue(ScreenDecider.shouldBeOn(AUTO, true, false, Boolean.TRUE, false));
    }

    @Test
    public void scheduleAndIdle() {
        assertFalse(ScreenDecider.shouldBeOn(AUTO, true, false, null, false));
        assertFalse(ScreenDecider.shouldBeOn(AUTO, false, false, null, true));
        assertTrue(ScreenDecider.shouldBeOn(AUTO, false, false, null, false));
    }
}
