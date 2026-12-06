package pt.eduardo.painelha.core;

import java.util.List;

/** Horário de ecrã desligado. Dias 1=segunda … 7=domingo; minutos do dia 0–1439. */
public final class Schedule {
    private static final int DAY = 24 * 60;

    private Schedule() {}

    public static boolean isOff(List<OffPeriod> periods, int dayOfWeek, int minuteOfDay) {
        int yesterday = dayOfWeek == 1 ? 7 : dayOfWeek - 1;
        for (OffPeriod p : periods) {
            int s = p.startMinute(), e = p.endMinute();
            if (s < e) {
                if (p.hasDay(dayOfWeek) && minuteOfDay >= s && minuteOfDay < e) return true;
            } else {
                if (p.hasDay(dayOfWeek) && minuteOfDay >= s) return true;
                if (p.hasDay(yesterday) && minuteOfDay < e) return true;
            }
        }
        return false;
    }

    /** Minutos até o estado (desligado/ligado) mudar; −1 se nunca muda na próxima semana. */
    public static int minutesUntilNextChange(List<OffPeriod> periods, int dayOfWeek, int minuteOfDay) {
        if (periods.isEmpty()) return -1;
        boolean now = isOff(periods, dayOfWeek, minuteOfDay);
        int day = dayOfWeek, minute = minuteOfDay;
        for (int i = 1; i <= 8 * DAY; i++) {
            minute++;
            if (minute == DAY) {
                minute = 0;
                day = day == 7 ? 1 : day + 1;
            }
            if (isOff(periods, day, minute) != now) return i;
        }
        return -1;
    }
}
