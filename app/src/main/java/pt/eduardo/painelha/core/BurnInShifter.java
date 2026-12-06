package pt.eduardo.painelha.core;

/**
 * Anti-queima: deslocamento (dx, dy) em píxeis para cada passo. Cada eixo segue uma
 * onda triangular de 1 px por passo (amplitudes max e max−1, para percorrer posições
 * diferentes); começa em (0,0) e repete-se ao fim de period(max) passos.
 */
public final class BurnInShifter {
    private BurnInShifter() {}

    public static int[] offsetFor(int step, int maxPixels) {
        if (maxPixels <= 0) return new int[] {0, 0};
        int s = Math.floorMod(step, period(maxPixels));
        return new int[] {triangle(s, maxPixels), triangle(s, maxPixels - 1)};
    }

    public static int period(int maxPixels) {
        if (maxPixels <= 0) return 1;
        int a = 4 * maxPixels;
        int b = maxPixels > 1 ? 4 * (maxPixels - 1) : 1;
        return a / gcd(a, b) * b;
    }

    /** 0 → a → 0 → −a → 0, 1 px por passo. */
    private static int triangle(int s, int a) {
        if (a <= 0) return 0;
        int t = s % (4 * a);
        if (t <= a) return t;
        if (t <= 3 * a) return 2 * a - t;
        return t - 4 * a;
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
