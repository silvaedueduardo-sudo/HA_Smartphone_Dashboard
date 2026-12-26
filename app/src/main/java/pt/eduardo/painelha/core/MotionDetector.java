package pt.eduardo.painelha.core;

/**
 * Movimento por diferença entre imagens reduzidas a 16x12 quadrados de brilho.
 * Mudanças de luz iguais em toda a imagem (candeeiro, brilho do ecrã) são descontadas.
 * As imagens nunca saem desta classe: só fica a última grelha de médias.
 */
public final class MotionDetector {
    public static final int COLS = 16;
    public static final int ROWS = 12;
    public static final int CELLS = COLS * ROWS;
    static final float DARK_MEAN = 12f;
    static final long CONFIRM_MS = 1500;

    private MotionSensitivity sensitivity = MotionSensitivity.MEDIUM;
    private float[] previous;
    private float previousMean;
    private long candidateAt = Long.MIN_VALUE;
    private long suppressedUntil = Long.MIN_VALUE;
    private boolean dark;

    public void setSensitivity(MotionSensitivity s) {
        sensitivity = s;
    }

    /** Ignora as imagens até now + durationMs e recomeça do zero. */
    public void suppress(long nowMillis, long durationMs) {
        suppressedUntil = Math.max(suppressedUntil, nowMillis + durationMs);
        previous = null;
        candidateAt = Long.MIN_VALUE;
    }

    /** Verdadeiro se a última imagem estava escura demais para ver movimento. */
    public boolean isDark() {
        return dark;
    }

    /** @return true quando duas imagens próximas confirmam movimento. */
    public boolean onFrame(float[] grid, long nowMillis) {
        float mean = 0;
        for (float v : grid) mean += v;
        mean /= grid.length;
        dark = mean < DARK_MEAN;
        if (dark || nowMillis < suppressedUntil) {
            previous = null;
            candidateAt = Long.MIN_VALUE;
            return false;
        }
        boolean moved = false;
        if (previous != null) {
            float gain = mean / previousMean;
            boolean lightChanged = gain > 1.25f || gain < 0.8f;
            int changed = 0;
            for (int i = 0; i < grid.length; i++) {
                if (Math.abs(grid[i] - previous[i] * gain) > sensitivity.threshold) changed++;
            }
            moved = !lightChanged && changed >= sensitivity.minCells && changed < CELLS * 0.7f;
        }
        previous = grid.clone();
        previousMean = mean;
        if (!moved) return false;
        boolean confirmed = candidateAt != Long.MIN_VALUE && nowMillis - candidateAt <= CONFIRM_MS;
        candidateAt = nowMillis;
        return confirmed;
    }

    /** Médias de brilho a partir do plano Y (NV21) de uma imagem. */
    public static float[] grid(byte[] y, int width, int height) {
        float[] out = new float[CELLS];
        int cw = width / COLS;
        int ch = height / ROWS;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int sum = 0;
                for (int j = 0; j < ch; j++) {
                    int row = (r * ch + j) * width + c * cw;
                    for (int i = 0; i < cw; i++) sum += y[row + i] & 0xFF;
                }
                out[r * COLS + c] = sum / (float) (cw * ch);
            }
        }
        return out;
    }
}
