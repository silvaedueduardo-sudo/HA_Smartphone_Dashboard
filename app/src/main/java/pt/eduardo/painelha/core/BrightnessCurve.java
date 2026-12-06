package pt.eduardo.painelha.core;

/** Converte lux em % de brilho por interpolação linear entre os pontos da curva. */
public final class BrightnessCurve {
    private final int[][] points;

    /** points: [[lux, %], ...] com lux crescente (validado pelo ConfigParser). */
    public BrightnessCurve(int[][] points) {
        this.points = Config.copy(points);
    }

    public int percentFor(float lux) {
        if (lux <= points[0][0]) return points[0][1];
        int last = points.length - 1;
        if (lux >= points[last][0]) return points[last][1];
        for (int i = 1; i <= last; i++) {
            if (lux <= points[i][0]) {
                float x0 = points[i - 1][0], y0 = points[i - 1][1];
                float x1 = points[i][0], y1 = points[i][1];
                return Math.round(y0 + (y1 - y0) * (lux - x0) / (x1 - x0));
            }
        }
        return points[last][1];
    }
}
