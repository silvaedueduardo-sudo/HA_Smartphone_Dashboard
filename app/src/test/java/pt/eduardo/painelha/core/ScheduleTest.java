package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class ScheduleTest {
    private static final int MON = 1, TUE = 2, WED = 3, SAT = 6, SUN = 7;

    private static int hm(int h, int m) { return h * 60 + m; }

    private static boolean[] days(int... d) {
        boolean[] out = new boolean[8];
        for (int x : d) out[x] = true;
        return out;
    }

    private static List<OffPeriod> one(int start, int end, boolean[] days) {
        return Collections.singletonList(new OffPeriod(start, end, days));
    }

    @Test
    public void crossesMidnight() {
        List<OffPeriod> p = one(hm(23, 30), hm(7, 0), OffPeriod.allDays());
        assertFalse(Schedule.isOff(p, MON, hm(23, 29)));
        assertTrue(Schedule.isOff(p, MON, hm(23, 30)));
        assertTrue(Schedule.isOff(p, TUE, hm(6, 59)));
        assertFalse(Schedule.isOff(p, TUE, hm(7, 0)));
    }

    @Test
    public void dayBelongsToStart() {
        List<OffPeriod> p = one(hm(23, 30), hm(7, 0), days(SAT));
        assertTrue(Schedule.isOff(p, SAT, hm(23, 45)));
        assertTrue(Schedule.isOff(p, SUN, hm(6, 0)));
        assertFalse(Schedule.isOff(p, SUN, hm(23, 45)));
        assertFalse(Schedule.isOff(p, MON, hm(6, 0)));
    }

    @Test
    public void sameDayPeriod() {
        List<OffPeriod> p = one(hm(13, 0), hm(15, 0), days(1, 2, 3, 4, 5));
        assertTrue(Schedule.isOff(p, WED, hm(14, 0)));
        assertFalse(Schedule.isOff(p, SAT, hm(14, 0)));
    }

    @Test
    public void nextChange() {
        List<OffPeriod> p = one(hm(23, 30), hm(7, 0), OffPeriod.allDays());
        assertEquals(30, Schedule.minutesUntilNextChange(p, MON, hm(23, 0)));
        assertEquals(450, Schedule.minutesUntilNextChange(p, MON, hm(23, 30)));
        assertEquals(-1, Schedule.minutesUntilNextChange(Collections.<OffPeriod>emptyList(), MON, 0));
    }
}
