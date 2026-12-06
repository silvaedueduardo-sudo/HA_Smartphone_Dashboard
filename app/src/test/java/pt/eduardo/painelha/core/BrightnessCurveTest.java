package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BrightnessCurveTest {
    private final BrightnessCurve curve = new BrightnessCurve(Config.defaults().brilhoCurva());

    @Test
    public void interpolatesBetweenPoints() {
        assertEquals(28, curve.percentFor(55f));
    }

    @Test
    public void clampsBelowAndAbove() {
        assertEquals(5, curve.percentFor(-3f));
        assertEquals(100, curve.percentFor(50000f));
    }

    @Test
    public void exactPoint() {
        assertEquals(80, curve.percentFor(500f));
    }

    @Test
    public void singlePointCurveIsConstant() {
        assertEquals(42, new BrightnessCurve(new int[][] {{10, 42}}).percentFor(5000f));
    }
}
