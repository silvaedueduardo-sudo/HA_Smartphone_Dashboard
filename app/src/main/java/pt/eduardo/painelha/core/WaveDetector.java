package pt.eduardo.painelha.core;

/**
 * Deteta um aceno: sensor tapado e destapado entre 50 ms e 1,5 s, desde que o sensor
 * estivesse destapado há pelo menos 0,5 s antes de ser tapado. Ignora também os sinais
 * durante uma janela de supressão (a seguir a mudanças de ecrã), porque alguns sensores
 * (ex.: APDS-9922 do ZTE Blade A512) mandam um "tapado→destapado" falso ao reativar.
 */
public final class WaveDetector {
    static final long MIN_MS = 50;
    static final long MAX_MS = 1500;
    static final long MIN_FAR_BEFORE_MS = 500;

    private boolean covered;
    private boolean coverValid;
    private long coveredAt;
    private boolean seenFar;
    private long farSince;
    private long suppressedUntil = Long.MIN_VALUE;

    /** Ignora sinais até now + durationMs; um "tapado" em curso deixa de contar. */
    public void suppress(long nowMillis, long durationMs) {
        suppressedUntil = Math.max(suppressedUntil, nowMillis + durationMs);
        coverValid = false;
    }

    /** @return true quando um aceno válido acaba de terminar. */
    public boolean onProximity(boolean nowCovered, long nowMillis) {
        boolean suppressed = nowMillis < suppressedUntil;
        if (nowCovered) {
            if (!covered) {
                covered = true;
                coveredAt = nowMillis;
                coverValid = !suppressed && seenFar && nowMillis - farSince >= MIN_FAR_BEFORE_MS;
            }
            return false;
        }
        boolean wasCovered = covered;
        covered = false;
        if (wasCovered || !seenFar) {
            farSince = nowMillis;
        }
        seenFar = true;
        if (!wasCovered || suppressed || !coverValid) {
            return false;
        }
        long held = nowMillis - coveredAt;
        return held >= MIN_MS && held <= MAX_MS;
    }
}
