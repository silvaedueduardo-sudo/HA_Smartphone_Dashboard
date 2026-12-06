package pt.eduardo.painelha.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class VersionTest {
    @Test
    public void nameIsSet() {
        assertEquals("0.1.0", Version.NAME);
    }
}
