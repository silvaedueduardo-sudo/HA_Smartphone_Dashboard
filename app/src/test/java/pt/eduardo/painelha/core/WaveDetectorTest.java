package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WaveDetectorTest {

    /** Detetor que já viu o sensor destapado desde t=0. */
    private static WaveDetector settled() {
        WaveDetector w = new WaveDetector();
        w.onProximity(false, 0);
        return w;
    }

    @Test
    public void quickPassIsWave() {
        WaveDetector w = settled();
        assertFalse(w.onProximity(true, 1000));
        assertTrue(w.onProximity(false, 1400));
    }

    @Test
    public void tooShortIsNoise() {
        WaveDetector w = settled();
        w.onProximity(true, 1000);
        assertFalse(w.onProximity(false, 1030));
    }

    @Test
    public void heldIsNotWave() {
        WaveDetector w = settled();
        w.onProximity(true, 1000);
        assertFalse(w.onProximity(false, 3000));
    }

    @Test
    public void uncoverWithoutCover() {
        assertFalse(settled().onProximity(false, 1000));
    }

    @Test
    public void twoWavesInARow() {
        WaveDetector w = settled();
        w.onProximity(true, 1000);
        assertTrue(w.onProximity(false, 1300));
        w.onProximity(true, 2000);
        assertTrue(w.onProximity(false, 2200));
    }

    /** ZTE APDS-9922: ao (re)ativar, o sensor manda 0.0 e logo 5.0 sem ninguém passar a mão. */
    @Test
    public void activationPairIsIgnored() {
        WaveDetector w = new WaveDetector();
        w.onProximity(true, 0);
        assertFalse(w.onProximity(false, 400));
    }

    @Test
    public void coverSoonAfterUncoverIsIgnored() {
        WaveDetector w = settled();
        w.onProximity(true, 1000);
        w.onProximity(false, 1300);
        w.onProximity(true, 1500);
        assertFalse("tapado 200 ms depois de destapar", w.onProximity(false, 1800));
    }

    @Test
    public void suppressedWindowIgnoresEventsAndResets() {
        WaveDetector w = settled();
        w.suppress(1000, 2000);
        w.onProximity(true, 1100);
        assertFalse(w.onProximity(false, 1400));
        w.onProximity(false, 3100);
        w.onProximity(true, 4000);
        assertTrue(w.onProximity(false, 4300));
    }

    @Test
    public void coverStartedDuringSuppressionDoesNotCount() {
        WaveDetector w = settled();
        w.suppress(1000, 2000);
        w.onProximity(true, 2900);
        assertFalse(w.onProximity(false, 3200));
    }
}
