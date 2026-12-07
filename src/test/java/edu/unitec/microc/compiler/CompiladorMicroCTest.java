package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CompiladorMicroCTest {
    private final CompiladorMicroC compilador = new CompiladorMicroC();

    @Test
    void buildsAstWithOperatorPrecedence() {
        ResultadoCompilacion resultado = compilador.compile("int main(void) { int i, j; j = 9 + i * 8; return j; }", "programa.mc");

        FunctionDefinitionContext main = (FunctionDefinitionContext) resultado.arbol().externalDeclaration().getFirst();
        ExpressionContext asignacion = (ExpressionContext) ((ExpressionStatementContext) main.functionBody().statement(0)).expression();
        var suma = expresionReal(asignacion.derecha);
        assertEquals("+", operador(suma));
        assertEquals("*", operador(expresionReal(derecha(suma))));
        assertEquals(1, rango(main).inicio().linea());
        assertEquals("programa.mc", rango(main).nombreFuente());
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
        CompilationUnitContext ast = compilador.compile(fuente, "posicion.mc").arbol();
        assertEquals(fuente.length(), rango(ast).fin().desplazamiento());
        assertEquals(2, rango(ast).fin().linea());
        assertEquals(1, rango(ast).fin().columna());
    }

    @Test
    void subtractionIsLeftAssociativeAndGroupingChangesPrecedence() {
        FunctionDefinitionContext main = (FunctionDefinitionContext) compilador.compile(
                "int main(void) { return (9 - 3 - 1) * -2; }", "expr.mc")
                .arbol().externalDeclaration().getFirst();
        var producto = expresionReal(((ReturnStatementContext) main.functionBody().statement(0)).expression());
        var resta = expresionReal(izquierda(producto));
        assertEquals("*", operador(producto));
        assertEquals("-", operador(resta));
        assertEquals("-", operador(expresionReal(izquierda(resta))));
        assertEquals("1", expresionReal(derecha(resta)).getText());
        assertEquals("-", operador(expresionReal(derecha(producto))));
    }

    @Test
    void parsesPrototypeRecursionAndControlFlow() {
        String fuente = "int fact(int n); int fact(int n) { if (n <= 1) return 1; else return n * fact(n - 1); } int main(void) { return fact(5); }";
        CompilationUnitContext ast = compilador.compile(fuente, "fact.mc").arbol();
        assertEquals(3, ast.externalDeclaration().size());
        assertEquals(false, ast.externalDeclaration().getFirst() instanceof FunctionDefinitionContext);
        assertEquals(true, ast.externalDeclaration().get(1) instanceof FunctionDefinitionContext);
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
        CompilationUnitContext ast = compilador.compile(fuente, "ciclo.mc").arbol();
        FunctionPrototypeContext printf = (FunctionPrototypeContext) ast.externalDeclaration().getFirst();
        FunctionDefinitionContext main = (FunctionDefinitionContext) ast.externalDeclaration().get(1);
        assertEquals("char*", tipoParametro(parametros(printf).getFirst()));
        assertEquals(true, variadica(printf));
        WhileStatementContext ciclo = (WhileStatementContext) main.functionBody().statement(1);
        IfStatementContext condicional = (IfStatementContext) ((BlockStatementContext) ciclo.statement()).statement(0);
        assertEquals(true, condicional.statement(1) instanceof ContinueStatementContext);
    }

    @Test
    void elseBelongsToNearestIf() {
        FunctionDefinitionContext main = (FunctionDefinitionContext) compilador.compile(
                "int main(void) { if (1) if (2) return 1; else return 2; return 0; }", "if.mc")
                .arbol().externalDeclaration().getFirst();
        IfStatementContext externo = (IfStatementContext) main.functionBody().statement(0);
        assertEquals(null, externo.statement(1));
        assertEquals(true, ((IfStatementContext) externo.statement(0)).statement(1) instanceof ReturnStatementContext);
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
        var main = (FunctionDefinitionContext) resultado.arbol().externalDeclaration().getFirst();
        var ciclo = (RepeatStatementContext) main.functionBody().statement(1);
        assertEquals(1, ((BlockStatementContext) ciclo.statement()).statement().size());
        var condicion = expresionReal(ciclo.expression());
        assertEquals("==", operador(condicion));
        assertEquals("i", resultado.simbolos().bindingOf(izquierda(condicion)).nombre());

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

