package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class BatteryEstimatorTest {
    private static final long MIN = 60_000L;

    @Test
    public void currentInMicroampsIsConverted() {
        assertEquals(Integer.valueOf(850), BatteryEstimator.normalizeCurrentMa(-850_000L));
        assertEquals(Integer.valueOf(850), BatteryEstimator.normalizeCurrentMa(850_000L));
    }

    @Test
    public void currentInMilliampsIsKept() {
        assertEquals(Integer.valueOf(420), BatteryEstimator.normalizeCurrentMa(420L));
    }

    @Test
    public void unsupportedCurrentIsUnknown() {
        assertNull(BatteryEstimator.normalizeCurrentMa(0L));
        assertNull(BatteryEstimator.normalizeCurrentMa(Integer.MIN_VALUE));
        assertNull(BatteryEstimator.normalizeCurrentMa(Long.MIN_VALUE));
    }

    @Test
    public void capacityFromChargeCounter() {
        // 1 000 000 µAh a 50 % → 2000 mAh
        assertEquals(Integer.valueOf(2000), BatteryEstimator.capacityFromChargeCounter(1_000_000L, 50));
        assertNull(BatteryEstimator.capacityFromChargeCounter(0L, 50));
        assertNull(BatteryEstimator.capacityFromChargeCounter(1_000_000L, 0));
        assertNull("absurdo", BatteryEstimator.capacityFromChargeCounter(50_000_000_000L, 50));
    }

    @Test
    public void chargingTimeFromCurrent() {
        BatteryEstimator e = new BatteryEstimator();
        // 2000 mAh, 23 % → faltam 1540 mAh a 500 mA → 184,8 min
        assertEquals(Integer.valueOf(185), e.minutesRemaining(23, true, 500, 2000, 0));
    }

    @Test
    public void dischargingTimeFromCurrent() {
        BatteryEstimator e = new BatteryEstimator();
        // 2000 mAh a 50 % = 1000 mAh a 250 mA → 240 min
        assertEquals(Integer.valueOf(240), e.minutesRemaining(50, false, 250, 2000, 0));
    }

    @Test
    public void fullAndChargingIsZero() {
        assertEquals(Integer.valueOf(0), new BatteryEstimator().minutesRemaining(100, true, null, null, 0));
    }

    @Test
    public void tinyCurrentIsNotUsed() {
        assertNull(new BatteryEstimator().minutesRemaining(50, true, 3, 2000, 0));
    }

    @Test
    public void rateFallbackWhenNoCurrent() {
        BatteryEstimator e = new BatteryEstimator();
        e.addSample(0, 20, true);
        e.addSample(10 * MIN, 25, true);
        // 5 % em 10 min → faltam 75 % → 150 min
        assertEquals(Integer.valueOf(150), e.minutesRemaining(25, true, null, null, 10 * MIN));
    }

    @Test
    public void rateFallbackDischarging() {
        BatteryEstimator e = new BatteryEstimator();
        e.addSample(0, 80, false);
        e.addSample(20 * MIN, 78, false);
        // 2 % em 20 min → 78 % → 780 min
        assertEquals(Integer.valueOf(780), e.minutesRemaining(78, false, null, null, 20 * MIN));
    }

    @Test
    public void rateNeedsEnoughTimeAndChange() {
        BatteryEstimator e = new BatteryEstimator();
        e.addSample(0, 20, true);
        e.addSample(2 * MIN, 21, true);
        assertNull("pouco tempo", e.minutesRemaining(21, true, null, null, 2 * MIN));
        e.addSample(10 * MIN, 21, true);
        assertEquals("1 % em 10 min", Integer.valueOf(790), e.minutesRemaining(21, true, null, null, 10 * MIN));

        BatteryEstimator flat = new BatteryEstimator();
        flat.addSample(0, 50, true);
        flat.addSample(10 * MIN, 50, true);
        assertNull("sem variação", flat.minutesRemaining(50, true, null, null, 10 * MIN));
    }

    @Test
    public void historyResetsWhenChargingStateChanges() {
        BatteryEstimator e = new BatteryEstimator();
        e.addSample(0, 20, true);
        e.addSample(10 * MIN, 25, true);
        e.addSample(11 * MIN, 25, false);
        assertNull(e.minutesRemaining(25, false, null, null, 11 * MIN));
    }

    @Test
    public void oldSamplesAreDropped() {
        BatteryEstimator e = new BatteryEstimator();
        e.addSample(0, 10, true);
        e.addSample(60 * MIN, 40, true);
        e.addSample(70 * MIN, 42, true);
        // janela 30 min: só conta 60→70 (2 % em 10 min) → 58 % → 290 min
        assertEquals(Integer.valueOf(290), e.minutesRemaining(42, true, null, null, 70 * MIN));
    }

    @Test
    public void formatDuration() {
        assertEquals("—", BatteryEstimator.format(null));
        assertEquals("cheia", BatteryEstimator.format(0));
        assertEquals("45 min", BatteryEstimator.format(45));
        assertEquals("3 h 05 min", BatteryEstimator.format(185));
        assertEquals("mais de 2 dias", BatteryEstimator.format(3000));
    }
}
