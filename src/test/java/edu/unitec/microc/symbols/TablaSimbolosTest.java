package edu.unitec.microc.symbols;

import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import edu.unitec.microc.compiler.CompiladorMicroC;
import edu.unitec.microc.diagnostics.*;
import edu.unitec.microc.types.TipoMicroC;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TablaSimbolosTest {
    private final CompiladorMicroC compilador = new CompiladorMicroC();

    @Test
    void storesTypesAndResolvesNearestDeclaration() {
        var resultado = compilador.compile("int x; int main(void) { char x; { x = 'a'; } return 0; }", "scope.mc");
        FunctionDefinitionContext main = (FunctionDefinitionContext) resultado.arbol().externalDeclaration().get(1);
        BlockStatementContext bloque = (BlockStatementContext) main.functionBody().statement(0);
        var asignacion = ((ExpressionStatementContext) bloque.statement(0)).expression();
        var nombre = expresionReal(asignacion.izquierda);
        Ambito local = resultado.simbolos().scopeOf(main.functionBody());
        assertSame(local, resultado.simbolos().scopeOf(bloque).padre());
        assertSame(local.resolveLocal("x"), resultado.simbolos().bindingOf(nombre));
        assertEquals(TipoMicroC.CHAR, resultado.simbolos().bindingOf(nombre).tipo());
        assertEquals(TipoMicroC.INT, resultado.simbolos().global().resolveLocal("x").tipo());
        assertNull(resultado.simbolos().global().padre());
    }

    @Test
    void prototypeAndDefinitionShareSymbolAndAllowRecursion() {
        var resultado = compilador.compile("int f(int n); int f(int x) { return f(x); } int main(void) { return 0; }", "rec.mc");
        SimboloFuncion f = (SimboloFuncion) resultado.simbolos().global().resolve("f");
        assertTrue(f.definida());
        assertEquals(java.util.List.of(TipoMicroC.INT), f.tiposParametros());
        FunctionDefinitionContext definicion = (FunctionDefinitionContext) resultado.arbol().externalDeclaration().get(1);
        var llamada = expresionReal(((ReturnStatementContext) definicion.functionBody().statement(0)).expression());
        assertSame(f, resultado.simbolos().bindingOf(llamada));
    }

    @Test
    void rejectsDuplicateVariablesAndParameters() {
        rejects("int x, x;", "ya fue declarado");
        rejects("int f(int x, char x) { return 0; }", "ya fue declarado");
        rejects("int f(int x) { int x; return x; }", "ya fue declarado");
    }

    @Test
    void rejectsConflictingDeclarationsAndMultipleDefinitions() {
        rejects("int f(void); char f(void);", "incompatible");
        rejects("int f(int x); int f(char x);", "incompatible");
        rejects("int f(void) { return 0; } int f(void) { return 1; }", "ya tiene una definicion");
        rejects("int f; int f(void);", "incompatible");
    }

    @Test
    void resolvesInSourceOrderAndDoesNotLeakFunctionLocals() {
        rejects("int f(void) { return g(); } int g(void) { return 0; }", "no fue declarado");
        rejects("int f(void) { return x; } int x;", "no fue declarado");
        rejects("int f(void) { int x; return x; } int g(void) { return x; }", "no fue declarado");
        assertDoesNotThrow(() -> compilador.compile(
                "int g(void); int f(void) { return g(); } int g(void) { return 0; } int main(void) { return 0; }", "ok.mc"));
    }

    @Test
    void rejectsWrongSymbolCategoryAndHonorsShadowing() {
        rejects("int f(void) { int f; return f(); }", "no es una funcion");
        rejects("int f(void) { return f; }", "no se puede usar como variable");
    }

    @Test
    void prototypeParameterNamesDoNotEscapeAndBuilderCanBeReused() {
        rejects("int f(int n); int g(void) { return n; }", "no fue declarado");
        assertDoesNotThrow(() -> compilador.compile("int x; int main(void) { return 0; }", "a.mc"));
        assertDoesNotThrow(() -> compilador.compile("char x; int main(void) { return 0; }", "b.mc"));
    }

    @Test
    void reportsFirstNameErrorWithPosition() {
        var excepcion = assertThrows(ExcepcionCompilacion.class,
                () -> compilador.compile("int f(void) {\n return missing + other;\n}", "error.mc"));
        assertEquals(ClaseDiagnostico.SEMANTIC, excepcion.diagnostico().clase());
        assertEquals(2, excepcion.diagnostico().rango().inicio().linea());
        assertEquals(9, excepcion.diagnostico().rango().inicio().columna());
        assertTrue(excepcion.diagnostico().mensaje().contains("missing"));
    }

    private void rejects(String fuente, String mensaje) {
        var excepcion = assertThrows(ExcepcionCompilacion.class, () -> compilador.compile(fuente, "error.mc"));
        assertEquals(ClaseDiagnostico.SEMANTIC, excepcion.diagnostico().clase());
        assertTrue(excepcion.diagnostico().mensaje().contains(mensaje), excepcion.getMessage());
    }
}
