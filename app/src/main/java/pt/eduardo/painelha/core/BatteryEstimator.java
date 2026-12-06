package pt.eduardo.painelha.core;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Estima o tempo até cheia (a carregar) ou até vazia (a descarregar).
 * Usa a corrente e a capacidade quando o telemóvel as dá; caso contrário,
 * a velocidade a que a percentagem mudou nos últimos 30 minutos.
 */
public final class BatteryEstimator {
    static final long WINDOW_MS = 30 * 60_000L;
    static final long MIN_SPAN_MS = 5 * 60_000L;
    static final int MIN_USEFUL_MA = 10;

    private static final class Sample {
        final long t;
        final int level;
        Sample(long t, int level) { this.t = t; this.level = level; }
    }

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private Boolean samplesCharging;

    public void addSample(long nowMillis, int level, boolean charging) {
        if (samplesCharging == null || samplesCharging != charging) {
            samples.clear();
            samplesCharging = charging;
        }
        samples.addLast(new Sample(nowMillis, level));
        Iterator<Sample> it = samples.iterator();
        while (it.hasNext() && samples.size() > 1) {
            if (it.next().t < nowMillis - WINDOW_MS) it.remove(); else break;
        }
    }

    /** Corrente em mA (sempre positiva) a partir do valor do sistema (µA ou mA); null se desconhecida. */
    public static Integer normalizeCurrentMa(long raw) {
        if (raw == 0 || raw == Integer.MIN_VALUE || raw == Integer.MAX_VALUE || raw == Long.MIN_VALUE) {
            return null;
        }
        long abs = Math.abs(raw);
        if (abs > 10_000) abs = Math.round(abs / 1000.0);
        return (int) abs;
    }

    /** Capacidade total em mAh a partir do contador de carga (µAh) e da percentagem; null se absurda. */
    public static Integer capacityFromChargeCounter(long counterMicroAh, int level) {
        if (counterMicroAh <= 0 || level <= 0) return null;
        long mah = Math.round(counterMicroAh / 1000.0 * 100.0 / level);
        return mah >= 300 && mah <= 20_000 ? (int) mah : null;
    }

    /** Minutos até cheia (a carregar) ou vazia (a descarregar); null se não há dados para estimar. */
    public Integer minutesRemaining(int level, boolean charging, Integer currentMa, Integer capacityMah, long nowMillis) {
        if (charging && level >= 100) return 0;
        double missingPercent = charging ? 100 - level : level;
        if (currentMa != null && capacityMah != null && currentMa >= MIN_USEFUL_MA) {
            double mah = capacityMah * missingPercent / 100.0;
            return (int) Math.round(mah / currentMa * 60.0);
        }
        if (samplesCharging == null || samplesCharging != charging || samples.size() < 2) return null;
        Sample first = samples.peekFirst();
        Sample last = samples.peekLast();
        long span = last.t - first.t;
        int delta = last.level - first.level;
        if (span < MIN_SPAN_MS || (charging ? delta <= 0 : delta >= 0)) return null;
        double percentPerMin = Math.abs(delta) / (span / 60_000.0);
        return (int) Math.round(missingPercent / percentPerMin);
    }

    public static String format(Integer minutes) {
        if (minutes == null) return "—";
        if (minutes == 0) return "cheia";
        if (minutes >= 2 * 24 * 60) return "mais de 2 dias";
        if (minutes < 60) return minutes + " min";
        return (minutes / 60) + " h " + String.format(java.util.Locale.ROOT, "%02d", minutes % 60) + " min";
    }
}
