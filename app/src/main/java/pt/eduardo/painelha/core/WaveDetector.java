package pt.eduardo.painelha.core;

/** Deteta um aceno: sensor tapado e destapado entre 50 ms e 1,5 s. */
public final class WaveDetector {
    static final long MIN_MS = 50;
    static final long MAX_MS = 1500;

    private boolean covered;
    private long coveredAt;

    /** @return true quando um aceno acaba de terminar. */
    public boolean onProximity(boolean nowCovered, long nowMillis) {
        if (nowCovered) {
            if (!covered) {
                covered = true;
                coveredAt = nowMillis;
            }
            return false;
        }
        if (!covered) return false;
        covered = false;
        long held = nowMillis - coveredAt;
        return held >= MIN_MS && held <= MAX_MS;
    }
}
