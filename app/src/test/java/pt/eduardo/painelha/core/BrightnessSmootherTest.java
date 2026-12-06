package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BrightnessSmootherTest {

    @Test
    public void firstSampleAppliesImmediately() {
        BrightnessSmoother s = new BrightnessSmoother(5, 10f, 3f);
        assertEquals(37f, s.update(37f, 0), 0.001f);
    }

    @Test
    public void smootherIgnoresSmallChanges() {
        BrightnessSmoother s = new BrightnessSmoother(5, 10f, 3f);
        long t = 0;
        for (int i = 0; i < 5; i++) {
            s.update(40f, t += 1000);
        }
        assertEquals(40f, s.update(41f, t += 1000), 0.001f);
        assertEquals(40f, s.update(41f, t += 1000), 0.001f);
    }

    @Test
    public void smootherLimitsStep() {
        BrightnessSmoother s = new BrightnessSmoother(1, 10f, 0f);
        assertEquals(20f, s.update(20f, 0), 0.001f);
        assertEquals(30f, s.update(80f, 1000), 0.001f);
        assertEquals(40f, s.update(80f, 2000), 0.001f);
    }

    @Test
    public void smootherAveragesSpikes() {
        BrightnessSmoother s = new BrightnessSmoother(5, 100f, 3f);
        long t = 0;
        for (int i = 0; i < 5; i++) {
            s.update(40f, t += 1000);
        }
        float out = s.update(100f, t += 1000);
        assertTrue("saltou para " + out, out - 40f <= 12f);
    }
}
