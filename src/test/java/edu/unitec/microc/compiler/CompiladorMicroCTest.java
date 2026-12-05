package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.ast.ArbolSintactico;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CompiladorMicroCTest {
    private final CompiladorMicroC compilador = new CompiladorMicroC();

    @Test
    void buildsAstWithOperatorPrecedence() {
        ResultadoCompilacion resultado = compilador.compile("int main(void) { int i, j; j = 9 + i * 8; return j; }", "programa.mc");

        ArbolSintactico.Funcion main = (ArbolSintactico.Funcion) resultado.ast().declaraciones().getFirst();
        ArbolSintactico.Asignacion asignacion = (ArbolSintactico.Asignacion) ((ArbolSintactico.SentenciaExpresion) main.cuerpo().sentencias().getFirst()).expresion();
        ArbolSintactico.Binaria suma = (ArbolSintactico.Binaria) asignacion.valor();
        assertEquals("+", suma.operador());
        assertEquals("*", ((ArbolSintactico.Binaria) suma.derecha()).operador());
        assertEquals(1, main.rango().inicio().linea());
        assertEquals("programa.mc", main.rango().nombreFuente());
    }

    @Test
    void rejectsEmptyProgram() {
        ExcepcionCompilacion excepcion = assertThrows(ExcepcionCompilacion.class,
                () -> compilador.compile("", "vacio.mc"));
        assertEquals(ClaseDiagnostico.SYNTACTIC, excepcion.diagnostico().clase());
    }

    @Test
    void programSpanEndsAtEofWithoutCountingItsDisplayText() {
        String fuente = "int main(void) { return 0; }\n";
        ArbolSintactico.Programa ast = compilador.compile(fuente, "posicion.mc").ast();
        assertEquals(fuente.length(), ast.rango().fin().desplazamiento());
        assertEquals(2, ast.rango().fin().linea());
        assertEquals(1, ast.rango().fin().columna());
    }

    @Test
    void subtractionIsLeftAssociativeAndGroupingChangesPrecedence() {
        ArbolSintactico.Funcion main = (ArbolSintactico.Funcion) compilador.compile(
                "int main(void) { return (9 - 3 - 1) * -2; }", "expr.mc")
                .ast().declaraciones().getFirst();
        ArbolSintactico.Binaria producto = (ArbolSintactico.Binaria) ((ArbolSintactico.Retorno) main.cuerpo().sentencias().getFirst()).valor();
        ArbolSintactico.Binaria resta = (ArbolSintactico.Binaria) producto.izquierda();
        assertEquals("*", producto.operador());
        assertEquals("-", resta.operador());
        assertEquals("-", ((ArbolSintactico.Binaria) resta.izquierda()).operador());
        assertEquals("1", ((ArbolSintactico.LiteralEntero) resta.derecha()).texto());
        assertEquals("-", ((ArbolSintactico.Unaria) producto.derecha()).operador());
    }

    @Test
    void parsesPrototypeRecursionAndControlFlow() {
        String fuente = "int fact(int n); int fact(int n) { if (n <= 1) return 1; else return n * fact(n - 1); } int main(void) { return fact(5); }";
        ArbolSintactico.Programa ast = compilador.compile(fuente, "fact.mc").ast();
        assertEquals(3, ast.declaraciones().size());
        assertEquals(false, ((ArbolSintactico.Funcion) ast.declaraciones().getFirst()).isDefinition());
        assertEquals(true, ((ArbolSintactico.Funcion) ast.declaraciones().get(1)).isDefinition());
    }

    @Test
    void rejectsMissingSemicolonWithPosition() {
        ExcepcionCompilacion excepcion = assertThrows(ExcepcionCompilacion.class,
                () -> compilador.compile("int main(void) {\n return 1\n}", "mal.mc"));
        assertEquals(ClaseDiagnostico.SYNTACTIC, excepcion.diagnostico().clase());
        assertEquals(3, excepcion.diagnostico().rango().inicio().linea());
        assertEquals(27, excepcion.diagnostico().rango().inicio().desplazamiento());
    }

    @Test
    void parsesVariadicPrototypeAndLoopStatements() {
        String fuente = "int printf(char *format, ...); int main(void) { int i; i = 0; while (i < 3) { if (i == 1) break; else continue; } return 0; }";
        ArbolSintactico.Programa ast = compilador.compile(fuente, "ciclo.mc").ast();
        ArbolSintactico.Funcion printf = (ArbolSintactico.Funcion) ast.declaraciones().getFirst();
        ArbolSintactico.Funcion main = (ArbolSintactico.Funcion) ast.declaraciones().get(1);
        assertEquals("char*", printf.parametros().getFirst().tipo());
        assertEquals(true, printf.variadica());
        ArbolSintactico.Mientras ciclo = (ArbolSintactico.Mientras) main.cuerpo().sentencias().get(1);
        ArbolSintactico.Condicional condicional = (ArbolSintactico.Condicional) ((ArbolSintactico.Bloque) ciclo.cuerpo()).sentencias().getFirst();
        assertEquals(true, condicional.ramaSino() instanceof ArbolSintactico.Continuacion);
    }

    @Test
    void elseBelongsToNearestIf() {
        ArbolSintactico.Funcion main = (ArbolSintactico.Funcion) compilador.compile(
                "int main(void) { if (1) if (2) return 1; else return 2; return 0; }", "if.mc")
                .ast().declaraciones().getFirst();
        ArbolSintactico.Condicional externo = (ArbolSintactico.Condicional) main.cuerpo().sentencias().getFirst();
        assertEquals(null, externo.ramaSino());
        assertEquals(true, ((ArbolSintactico.Condicional) externo.ramaEntonces()).ramaSino() instanceof ArbolSintactico.Retorno);
    }

    @Test
    void rechazaParametrosQueNoPermiteLaGramaticaBase() {
        for (String fuente : java.util.List.of(
                "int f(int *p);",
                "int f(char *p) { return 0; }",
                "int f(int p, ...) { return p; }")) {
            var error = assertThrows(ExcepcionCompilacion.class, () -> compilador.compile(fuente, "parametros.mc"));
            assertEquals(ClaseDiagnostico.SYNTACTIC, error.diagnostico().clase());
        }
    }

    @Test
    void construyeRepeatUntilConCuerpoYCondicion() {
        var resultado = compilador.compile(
                "int main(void) { int i; i = 0; repeat { i = i + 1; } until (i == 3); return i; }", "repeat.mc");
        var main = (ArbolSintactico.Funcion) resultado.ast().declaraciones().getFirst();
        var ciclo = (ArbolSintactico.RepetirHasta) main.cuerpo().sentencias().get(1);
        assertEquals(1, ((ArbolSintactico.Bloque) ciclo.cuerpo()).sentencias().size());
        var condicion = (ArbolSintactico.Binaria) ciclo.condicion();
        assertEquals("==", condicion.operador());
        assertEquals("i", resultado.simbolos().bindingOf(condicion.izquierda()).nombre());

        var error = assertThrows(ExcepcionCompilacion.class,
                () -> compilador.compile("int main(void) { repeat { break; } until (1) return 0; }", "repeat.mc"));
        assertEquals(ClaseDiagnostico.SYNTACTIC, error.diagnostico().clase());
    }

    @Test
    void antlrLexerStopsAtFirstUnexpectedCharacter() {
        ExcepcionCompilacion excepcion = assertThrows(
                ExcepcionCompilacion.class,
                () -> compilador.compile("@ #", "invalido.mc"));

        assertEquals(ClaseDiagnostico.LEXICAL, excepcion.diagnostico().clase());
        assertEquals(1, excepcion.diagnostico().rango().inicio().linea());
        assertEquals(1, excepcion.diagnostico().rango().inicio().columna());
    }
}

