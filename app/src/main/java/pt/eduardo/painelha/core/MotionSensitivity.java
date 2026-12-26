package pt.eduardo.painelha.core;

/** Sensibilidade da deteção de movimento pela câmara. */
public enum MotionSensitivity {
    LOW(16f, 7), MEDIUM(10f, 4), HIGH(7f, 2);

    final float threshold;
    final int minCells;

    MotionSensitivity(float threshold, int minCells) {
        this.threshold = threshold;
        this.minCells = minCells;
    }
}
