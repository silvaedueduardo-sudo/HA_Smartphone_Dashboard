package pt.eduardo.painelha.core;

/** Espera entre tentativas de ligação: 2 s, 4 s, 8 s … até 60 s. */
public final class Backoff {
    static final long FIRST_MS = 2000;
    static final long MAX_MS = 60000;

    private Backoff() {}

    public static long delayMillis(int attempt) {
        if (attempt < 0) attempt = 0;
        if (attempt >= 5) return MAX_MS;
        return Math.min(MAX_MS, FIRST_MS << attempt);
    }
}
