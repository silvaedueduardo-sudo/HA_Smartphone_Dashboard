package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WaveDetectorTest {

    @Test
    public void quickPassIsWave() {
        WaveDetector w = new WaveDetector();
        assertFalse(w.onProximity(true, 0));
        assertTrue(w.onProximity(false, 400));
    }

    @Test
    public void tooShortIsNoise() {
        WaveDetector w = new WaveDetector();
        w.onProximity(true, 0);
        assertFalse(w.onProximity(false, 30));
    }

    @Test
    public void heldIsNotWave() {
        WaveDetector w = new WaveDetector();
        w.onProximity(true, 0);
        assertFalse(w.onProximity(false, 2000));
    }

    @Test
    public void uncoverWithoutCover() {
        assertFalse(new WaveDetector().onProximity(false, 100));
    }

    @Test
    public void twoWavesInARow() {
        WaveDetector w = new WaveDetector();
        w.onProximity(true, 0);
        assertTrue(w.onProximity(false, 300));
        w.onProximity(true, 1000);
        assertTrue(w.onProximity(false, 1200));
    }
}
