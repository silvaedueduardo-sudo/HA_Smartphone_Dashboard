package pt.eduardo.painelha.core;

/**
 * Depois de alguém apagar o ecrã à mão, o movimento só o volta a ligar
 * quando a sala tiver estado parada durante um tempo (a pessoa saiu e voltou).
 */
public final class ReturnGate {
    private final long absenceMs;
    private boolean closed;
    private long lastMotion;

    public ReturnGate(long absenceMs) {
        this.absenceMs = absenceMs;
    }

    public void close(long nowMillis) {
        closed = true;
        lastMotion = nowMillis;
    }

    public void open() {
        closed = false;
    }

    /** @return true se este movimento pode ligar o ecrã. */
    public boolean onMotion(long nowMillis) {
        if (closed && nowMillis - lastMotion >= absenceMs) closed = false;
        lastMotion = nowMillis;
        return !closed;
    }
}
