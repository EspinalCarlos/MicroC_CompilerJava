package edu.unitec.microc.types;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TipoMicroCTest {
    @Test
    void voidIsNotAValueType() {
        assertFalse(TipoMicroC.VOID.isValueType());
        assertTrue(TipoMicroC.INT.isValueType());
        assertTrue(TipoMicroC.CHAR.isValueType());
        assertTrue(TipoMicroC.CHAR_POINTER.isValueType());
    }
}

