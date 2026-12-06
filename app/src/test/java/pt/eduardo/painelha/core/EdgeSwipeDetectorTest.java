package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EdgeSwipeDetectorTest {
    // ecrã 720x1280, borda 40 px, distância mínima 150 px
    private final EdgeSwipeDetector d = new EdgeSwipeDetector(720, 1280, 40, 150);

    @Test
    public void downOutsideEdgeIsIgnored() {
        assertFalse(d.onDown(600, 640));
        assertFalse(d.onMove(300));
    }

    @Test
    public void downOnEdgeOutsideMiddleBandIsIgnored() {
        assertFalse(d.onDown(710, 100));
        assertFalse(d.onDown(710, 1200));
    }

    @Test
    public void swipeLeftFromEdgeTriggersOnce() {
        assertTrue(d.onDown(710, 640));
        assertFalse(d.onMove(650));
        assertTrue(d.onMove(540));
        assertFalse("só uma vez", d.onMove(400));
    }

    @Test
    public void resetCancels() {
        d.onDown(710, 640);
        d.reset();
        assertFalse(d.onMove(400));
    }
}
