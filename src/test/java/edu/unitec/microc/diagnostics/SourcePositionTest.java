package edu.unitec.microc.diagnostics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SourcePositionTest {
    @Test
    void startUsesOneBasedCoordinates() {
        assertEquals(new SourcePosition(1, 1, 0), SourcePosition.start());
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> new SourcePosition(0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new SourcePosition(1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SourcePosition(1, 1, -1));
    }
}

