package pt.eduardo.painelha.core;

import java.util.Arrays;

/**
 * Período com o ecrã desligado. Minutos do dia 0–1439. Se start > end, o período
 * começa no dia indicado e continua no dia seguinte. Dias: 1=segunda … 7=domingo.
 */
public final class OffPeriod {
    private final int startMinute;
    private final int endMinute;
    private final boolean[] days;

    public OffPeriod(int startMinute, int endMinute, boolean[] days) {
        this.startMinute = startMinute;
        this.endMinute = endMinute;
        this.days = Arrays.copyOf(days, 8);
    }

    public static boolean[] allDays() {
        boolean[] d = new boolean[8];
        Arrays.fill(d, 1, 8, true);
        return d;
    }

    public int startMinute() { return startMinute; }

    public int endMinute() { return endMinute; }

    public boolean hasDay(int dayOfWeek) {
        return dayOfWeek >= 1 && dayOfWeek <= 7 && days[dayOfWeek];
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof OffPeriod)) return false;
        OffPeriod p = (OffPeriod) o;
        return startMinute == p.startMinute && endMinute == p.endMinute && Arrays.equals(days, p.days);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * startMinute + endMinute) + Arrays.hashCode(days);
    }
}
