package edu.unitec.microc.diagnostics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PosicionFuenteTest {
    @Test
    void startUsesOneBasedCoordinates() {
        assertEquals(new PosicionFuente(1, 1, 0), PosicionFuente.inicio());
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> new PosicionFuente(0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new PosicionFuente(1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PosicionFuente(1, 1, -1));
    }
}

