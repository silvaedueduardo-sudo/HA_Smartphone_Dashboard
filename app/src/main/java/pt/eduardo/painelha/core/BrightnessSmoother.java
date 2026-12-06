package pt.eduardo.painelha.core;

/**
 * Suaviza o brilho: média móvel dos últimos alvos, ignora variações abaixo do limiar
 * e limita a velocidade de mudança (%/s), para não haver saltos visíveis.
 */
public final class BrightnessSmoother {
    private final float[] window;
    private final float maxStepPerSecond;
    private final float threshold;
    private int count;
    private int next;
    private boolean started;
    private float current;
    private long lastMillis;

    public BrightnessSmoother(int windowSize, float maxStepPerSecond, float threshold) {
        this.window = new float[Math.max(1, windowSize)];
        this.maxStepPerSecond = maxStepPerSecond;
        this.threshold = threshold;
    }

    public float update(float targetPercent, long nowMillis) {
        window[next] = targetPercent;
        next = (next + 1) % window.length;
        count = Math.min(count + 1, window.length);

        if (!started) {
            started = true;
            current = targetPercent;
            lastMillis = nowMillis;
            return current;
        }

        float sum = 0f;
        for (int i = 0; i < count; i++) {
            sum += window[i];
        }
        float avg = sum / count;
        float elapsed = Math.max(0f, (nowMillis - lastMillis) / 1000f);
        lastMillis = nowMillis;

        float diff = avg - current;
        if (Math.abs(diff) < threshold) {
            return current;
        }
        float maxStep = maxStepPerSecond * elapsed;
        current += Math.max(-maxStep, Math.min(maxStep, diff));
        return current;
    }
}
