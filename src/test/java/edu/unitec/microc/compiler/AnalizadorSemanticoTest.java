package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnalizadorSemanticoTest {
    private final CompiladorMicroC compilador = new CompiladorMicroC();

    @Test
    void requiereDefinicionDeMainSinParametros() {
        rechazar("int main(void);", "debe definir main");
        rechazar("int main;", "debe definir main");
        rechazar("int main(int x) { return x; }", "sin parametros");
        aceptar("void main(void) { return; }");
    }

    @Test
    void validaAsignacionesYOperadores() {
        rechazar(cuerpo("int x; x = 'a';"), "valor de la asignacion");
        rechazar(cuerpo("(1 + 2) = 3;"), "destino de la asignacion");
        rechazar(cuerpo("'a' + 1;"), "operando de +");
        rechazar(cuerpo("-\"texto\";"), "operando de -");
        rechazar(cuerpo("1 == \"texto\";"), "operando de ==");
        aceptar(cuerpo("int x; (x) = (2 + 3) * -4;"));
    }

    @Test
    void validaFirmasYPermiteLlamadasVoidComoSentencia() {
        String declaracion = "int f(int x) { return x; } ";
        rechazar(declaracion + cuerpo("f();"), "cantidad incorrecta");
        rechazar(declaracion + cuerpo("f(1, 2);"), "cantidad incorrecta");
        rechazar(declaracion + cuerpo("f('a');"), "argumento 1 de f");
        rechazar("void f(void) { return; } " + cuerpo("if (f()) return 0;"), "condicion debe tener un valor");
        aceptar("void f(void) { return; } " + cuerpo("f();"));
        rechazar("void f(void) { return; } int g(int x, ...); " + cuerpo("g(1, f());"), "argumento variadico");
    }

    @Test
    void validaRetornosYContextoDeCiclos() {
        rechazar("int main(void) { return; }", "return sin valor");
        rechazar("void main(void) { return 1; }", "void no puede retornar");
        rechazar("int main(void) { return 'x'; }", "valor de return");
        rechazar(cuerpo("break;"), "break solo");
        rechazar(cuerpo("while (1) break;"), "bloque de ciclo");
        rechazar(cuerpo("{ while (1) continue; }"), "bloque de ciclo");
        rechazar(cuerpo("while (1) { break; } continue;"), "continue solo");
        aceptar(cuerpo("while (1) { while (1) { break; } if (1) continue; }"));
        aceptar(cuerpo("if ('a') return 1;"));
    }

    @Test
    void validaCondicionYSaltosDeRepeatUntil() {
        aceptar(cuerpo("repeat { while (1) { break; } if (1) continue; } until (1);"));
        aceptar(cuerpo("repeat printf(\"hola\"); until (1);"));
        rechazar(cuerpo("repeat continue; until (1);"), "bloque de ciclo");
        rechazar(cuerpo("repeat { break; } until (noDeclarada);"), "no fue declarado");
        rechazar("void f(void) { return; } " + cuerpo("repeat { break; } until (f());"),
                "condicion debe tener un valor");
        rechazar(cuerpo("repeat { break; } until (1); break;"), "bloque de ciclo");
    }

    @Test
    void priorizaElErrorSemanticoAnteriorEnElArchivo() {
        var error = rechazar("int main(void) {\n return 'a';\n inexistente = 1;\n}", "valor de return");
        assertEquals(2, error.diagnostico().rango().inicio().linea());
        rechazar(cuerpo("int x; x = 'a' + inexistente;"), "operando de +");
        rechazar(cuerpo("int x; repeat { x = 'a'; } until (inexistente);"), "valor de la asignacion");
        rechazar(cuerpo("inexistente = 1; return 'a';"), "no fue declarado");
        rechazar("int main(void) { return 'a'; } int x, x;", "valor de return");
    }

    @Test
    void validaFronteraDecimalConSigno() {
        aceptar(cuerpo("32767; -32768; -(00032768); 0xFFFF;"));
        rechazar(cuerpo("32768;"), "supera 32767");
        rechazar(cuerpo("+00032768;"), "supera 32767");
        rechazar(cuerpo("1 - 32768;"), "supera 32767");
    }

    @Test
    void validaFormatosDeRuntimeYTipoDeLectura() {
        aceptar(cuerpo("int numero; char letra; numero = scanf(\"%d\"); letra = scanf(\"%c\");"
                + "printf(\"100%%\"); printf(\"%d\", numero); printf(\"%c\\n\", letra);"));
        aceptar("int printf(char *formato, ...); " + cuerpo("printf(\"%d\", 7);"));
        rechazar(cuerpo("scanf(\"%s\");"), "solo acepta");
        rechazar(cuerpo("scanf(\"%d\", 1);"), "cantidad incorrecta");
        rechazar(cuerpo("printf(7);"), "debe ser una cadena");
        rechazar(cuerpo("printf(\"%d\");"), "no coincide");
        rechazar(cuerpo("printf(\"%d\", 'a');"), "argumento de printf");
        rechazar(cuerpo("printf(\"%d %c\", 1);"), "una conversion");
        rechazar(cuerpo("printf(\"fin %\");"), "incompleto");
        rechazar(cuerpo("printf(\"%x\", 1);"), "no soportada");
        rechazar(cuerpo("int numero; numero = scanf(\"%c\");"), "valor de la asignacion");
        rechazar(cuerpo("int printf; printf(\"hola\");"), "no es una funcion");
    }

    @Test
    void informaElPrimerErrorDeTiposConUbicacion() {
        var error = rechazar("int main(void) {\n    return 'a';\n    break;\n}", "valor de return");
        assertEquals(2, error.diagnostico().rango().inicio().linea());
        assertEquals(12, error.diagnostico().rango().inicio().columna());
    }

    private void aceptar(String fuente) {
        assertDoesNotThrow(() -> compilador.compile(fuente, "prueba.mc"));
    }

    private ExcepcionCompilacion rechazar(String fuente, String mensaje) {
        var error = assertThrows(ExcepcionCompilacion.class, () -> compilador.compile(fuente, "prueba.mc"));
        assertEquals(ClaseDiagnostico.SEMANTIC, error.diagnostico().clase());
        assertTrue(error.diagnostico().mensaje().contains(mensaje), error.getMessage());
        return error;
    }

    private String cuerpo(String sentencias) {
        return "int main(void) { " + sentencias + " return 0; }";
    }
}
