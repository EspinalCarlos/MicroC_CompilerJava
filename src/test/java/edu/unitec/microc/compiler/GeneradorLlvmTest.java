package edu.unitec.microc.compiler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
        return new GeneradorLlvm().generar(new CompiladorMicroC().compile(fuente, "prueba.mc"), false);
    }

    @Test
    void pliegaConstantesConLaSemanticaDe16Bits() {
        String fuente = "int main(void) { return 32767 + (2 * 3); }";
        var programa = new CompiladorMicroC().compile(fuente, "prueba.mc");
        var generador = new GeneradorLlvm();
        assertTrue(generador.generar(programa, false).contains("mul i16"));
        String optimizado = generador.generar(programa);
        assertTrue(optimizado.contains("ret i16 -32763"));
        assertFalse(optimizado.contains("mul i16"));
    }

    @Test
    void conservaLlamadasYDivisionesEntreCero() {
        var programa = new CompiladorMicroC().compile(
                "int f(void) { return 1; } int main(void) { return f() + (2 / 0); }", "prueba.mc");
        String llvm = new GeneradorLlvm().generar(programa);
        assertTrue(llvm.contains("call i16 @microc.f()"));
        assertTrue(llvm.contains("sdiv i32"));
    }
}
