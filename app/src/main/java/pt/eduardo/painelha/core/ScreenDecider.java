package pt.eduardo.painelha.core;

/** Decide se o ecrã deve estar ligado. Prioridade: modo forçado, tapado, utilizador, horário, inatividade. */
public final class ScreenDecider {
    private ScreenDecider() {}

    /**
     * @param scheduleOff      true se o horário (ativo) manda desligar agora
     * @param coverModeCovered true se a proximidade está em modo "tapado" e o sensor está tapado
     * @param userOverride     null = sem escolha do utilizador; true/false = ligado/desligado por aceno ou botão
     * @param idleExpired      true se passou o tempo sem toques e o ecrã não é "sempre ligado"
     */
    public static boolean shouldBeOn(ScreenMode mode, boolean scheduleOff, boolean coverModeCovered,
            Boolean userOverride, boolean idleExpired) {
        if (mode == ScreenMode.ON) return true;
        if (mode == ScreenMode.OFF) return false;
        if (coverModeCovered) return false;
        if (userOverride != null) return userOverride;
        if (scheduleOff) return false;
        return !idleExpired;
    }
}
