package edu.unitec.microc.types;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicroCTypeTest {
    @Test
    void voidIsNotAValueType() {
        assertFalse(MicroCType.VOID.isValueType());
        assertTrue(MicroCType.INT.isValueType());
        assertTrue(MicroCType.CHAR.isValueType());
        assertTrue(MicroCType.CHAR_POINTER.isValueType());
    }
}

