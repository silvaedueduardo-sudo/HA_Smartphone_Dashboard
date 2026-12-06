package pt.eduardo.painelha.core;

import java.util.ArrayDeque;

/**
 * Proteção contra ciclos liga/desliga: se o ecrã mudar de estado mais de maxChanges
 * vezes em windowMs, fica "disparada" durante cooldownMs.
 */
public final class FlapGuard {
    private final int maxChanges;
    private final long windowMs;
    private final long cooldownMs;
    private final ArrayDeque<Long> changes = new ArrayDeque<>();
    private long trippedUntil = Long.MIN_VALUE;

    public FlapGuard(int maxChanges, long windowMs, long cooldownMs) {
        this.maxChanges = maxChanges;
        this.windowMs = windowMs;
        this.cooldownMs = cooldownMs;
    }

    public void onScreenChange(long nowMillis) {
        changes.addLast(nowMillis);
        while (!changes.isEmpty() && changes.peekFirst() < nowMillis - windowMs) {
            changes.removeFirst();
        }
        if (changes.size() > maxChanges) {
            trippedUntil = nowMillis + cooldownMs;
            changes.clear();
        }
    }

    public boolean tripped(long nowMillis) {
        return nowMillis < trippedUntil;
    }
}
