package pt.eduardo.painelha.core;

/**
 * Deteta um arrasto da borda direita para o centro. Só começa num toque na
 * faixa da borda direita, no terço do meio da altura do ecrã.
 */
public final class EdgeSwipeDetector {
    private final int width;
    private final int height;
    private final int edgePx;
    private final int minDistancePx;
    private boolean tracking;
    private float startX;

    public EdgeSwipeDetector(int width, int height, int edgePx, int minDistancePx) {
        this.width = width;
        this.height = height;
        this.edgePx = edgePx;
        this.minDistancePx = minDistancePx;
    }

    /** @return true se o toque começou na zona (o chamador deve consumir os eventos). */
    public boolean onDown(float x, float y) {
        tracking = x >= width - edgePx && y >= height / 3f && y <= height * 2f / 3f;
        startX = x;
        return tracking;
    }

    /** @return true uma única vez, quando o arrasto passa a distância mínima. */
    public boolean onMove(float x) {
        if (tracking && startX - x >= minDistancePx) {
            tracking = false;
            return true;
        }
        return false;
    }

    public boolean isTracking() {
        return tracking;
    }

    public void reset() {
        tracking = false;
    }
}
