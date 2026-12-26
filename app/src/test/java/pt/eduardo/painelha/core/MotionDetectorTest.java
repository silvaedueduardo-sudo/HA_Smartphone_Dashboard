package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;

public class MotionDetectorTest {
    private final Random rnd = new Random(7);

    /** Sala parada com textura fixa, brilho médio e ruído. */
    private float[] room(double gain, double noise) {
        float[] g = new float[MotionDetector.CELLS];
        for (int i = 0; i < g.length; i++) {
            g[i] = (float) ((60 + (i * 37 % 90)) * gain + rnd.nextGaussian() * noise);
        }
        return g;
    }

    /** Pessoa: bloco de 3x6 células na coluna x. */
    private float[] person(int x, double noise) {
        float[] g = room(1, noise);
        for (int r = 4; r < 10; r++) {
            for (int c = x; c < x + 3; c++) g[r * MotionDetector.COLS + c] = 25;
        }
        return g;
    }

    private MotionDetector settled(MotionSensitivity s) {
        MotionDetector m = new MotionDetector();
        m.setSensitivity(s);
        for (int i = 0; i < 20; i++) assertFalse(m.onFrame(room(1, 0.8), i * 300L));
        return m;
    }

    @Test
    public void stillRoomIsQuiet() {
        for (MotionSensitivity s : MotionSensitivity.values()) {
            MotionDetector m = settled(s);
            for (int i = 20; i < 2000; i++) assertFalse(s + " " + i, m.onFrame(room(1, 0.8), i * 300L));
        }
    }

    @Test
    public void personWalkingIsSeenQuickly() {
        for (MotionSensitivity s : MotionSensitivity.values()) {
            MotionDetector m = settled(s);
            boolean seen = false;
            for (int i = 0; i < 4; i++) seen |= m.onFrame(person(i * 3, 0.8), 6000 + i * 300L);
            assertTrue(s.toString(), seen);
        }
    }

    @Test
    public void singleGlitchIsIgnored() {
        MotionDetector m = settled(MotionSensitivity.MEDIUM);
        float[] g = room(1, 0.8);
        g[50] = 255;
        assertFalse(m.onFrame(g, 6000));
        assertFalse(m.onFrame(room(1, 0.8), 6300));
        assertFalse(m.onFrame(room(1, 0.8), 6600));
    }

    @Test
    public void lightSwitchOrScreenGlowIsNotMotion() {
        MotionDetector m = settled(MotionSensitivity.HIGH);
        for (int i = 0; i < 12; i++) {
            assertFalse("passo " + i, m.onFrame(room(i < 6 ? 1.6 : 0.7, 0.8), 6000 + i * 300L));
        }
    }

    @Test
    public void tooDarkSeesNothing() {
        MotionDetector m = new MotionDetector();
        for (int i = 0; i < 100; i++) assertFalse(m.onFrame(room(0.05, 3), i * 300L));
        assertTrue(m.isDark());
    }

    @Test
    public void suppressionForgetsThePast() {
        MotionDetector m = settled(MotionSensitivity.HIGH);
        m.suppress(6000, 2500);
        assertFalse(m.onFrame(person(2, 0.8), 6300));
        assertFalse(m.onFrame(person(8, 0.8), 6600));
        assertFalse("primeira imagem depois só serve de referência", m.onFrame(person(8, 0.8), 8600));
        assertFalse(m.onFrame(person(8, 0.8), 8900));
    }

    @Test
    public void gridAveragesBlocks() {
        int w = MotionDetector.COLS * 4;
        int h = MotionDetector.ROWS * 4;
        byte[] y = new byte[w * h * 3 / 2];
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) y[r * w + c] = (byte) 200;
        float[] g = MotionDetector.grid(y, w, h);
        assertEquals(200f, g[0], 0.01f);
        assertEquals(0f, g[1], 0.01f);
        assertEquals(0f, g[MotionDetector.COLS], 0.01f);
    }
}
