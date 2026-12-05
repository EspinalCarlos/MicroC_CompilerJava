package edu.unitec.microc.compiler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneradorLlvmTest {
    @Test
    void generaAritmeticaYRetornosConTiposMicroC() {
        String ir = generar("char letra(void) { return 'A'; } int main(void) { return 2 + 3 * 4; }");
        assertTrue(ir.contains("define i8 @microc.letra()"));
        assertTrue(ir.contains("ret i8 65"));
        assertTrue(ir.contains("%t0 = mul i16 3, 4"));
        assertTrue(ir.contains("%t1 = add i16 2, %t0"));
        assertTrue(ir.contains("ret i16 %t1"));
    }

    @Test
    void interpretaHexadecimalYDecimalConCeros() {
        String ir = generar("int main(void) { return 0009 < 0xffff; }");
        assertTrue(ir.contains("icmp slt i16 9, -1"));
        assertTrue(ir.contains("zext i1 %t0 to i16"));
    }

    private String generar(String fuente) {
        return new GeneradorLlvm().generar(new CompiladorMicroC().compile(fuente, "prueba.mc"));
    }
}
