package pt.eduardo.painelha.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReturnGateTest {
    @Test
    public void openByDefault() {
        assertTrue(new ReturnGate(30_000).onMotion(1000));
    }

    /** Quem apagou o ecrã à mão continua na sala: só volta a ligar quando sair e voltar. */
    @Test
    public void afterManualOffNeedsAbsence() {
        ReturnGate g = new ReturnGate(30_000);
        g.close(0);
        assertFalse(g.onMotion(5_000));
        assertFalse(g.onMotion(25_000));
        assertFalse(g.onMotion(50_000));
        assertTrue(g.onMotion(81_000));
        assertTrue("fica aberta", g.onMotion(82_000));
    }
}
