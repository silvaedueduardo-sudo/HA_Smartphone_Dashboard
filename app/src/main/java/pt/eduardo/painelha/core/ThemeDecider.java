package pt.eduardo.painelha.core;

/** Tema escuro ou claro. Em "auto": escuro abaixo de 15 lux, claro acima de 30 lux, sem mudar entre os dois. */
public final class ThemeDecider {
    static final float DARK_BELOW = 15f;
    static final float LIGHT_ABOVE = 30f;

    private ThemeDecider() {}

    /** @param lux luz ambiente, ou valor negativo se não houver sensor (mantém o tema atual). */
    public static boolean isDark(ThemeMode mode, float lux, boolean currentlyDark) {
        if (mode == ThemeMode.DARK) return true;
        if (mode == ThemeMode.LIGHT) return false;
        if (lux < 0f) return currentlyDark;
        if (lux < DARK_BELOW) return true;
        if (lux > LIGHT_ABOVE) return false;
        return currentlyDark;
    }
}
