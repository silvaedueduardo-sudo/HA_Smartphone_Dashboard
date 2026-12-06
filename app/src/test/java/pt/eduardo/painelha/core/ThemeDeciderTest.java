package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThemeDeciderTest {
    private static final ThemeMode AUTO = ThemeMode.AUTO;

    @Test
    public void fixedModes() {
        assertTrue(ThemeDecider.isDark(ThemeMode.DARK, 5000f, false));
        assertFalse(ThemeDecider.isDark(ThemeMode.LIGHT, 0f, true));
    }

    @Test
    public void autoFollowsLight() {
        assertTrue(ThemeDecider.isDark(AUTO, 5f, false));
        assertFalse(ThemeDecider.isDark(AUTO, 50f, true));
    }

    @Test
    public void autoHysteresis() {
        assertTrue(ThemeDecider.isDark(AUTO, 20f, true));
        assertFalse(ThemeDecider.isDark(AUTO, 20f, false));
        assertTrue(ThemeDecider.isDark(AUTO, 15f, true));
        assertFalse(ThemeDecider.isDark(AUTO, 15f, false));
        assertTrue(ThemeDecider.isDark(AUTO, 30f, true));
        assertFalse(ThemeDecider.isDark(AUTO, 30f, false));
    }

    @Test
    public void autoWithoutSensorKeepsCurrent() {
        assertTrue(ThemeDecider.isDark(AUTO, -1f, true));
        assertFalse(ThemeDecider.isDark(AUTO, -1f, false));
    }
}
