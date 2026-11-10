package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.CompilationException;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import edu.unitec.microc.ast.Ast;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MicroCCompilerTest {
    private final MicroCCompiler compiler = new MicroCCompiler();

    @Test
    void buildsAstWithOperatorPrecedence() {
        CompilationResult result = compiler.compile("int main(void) { int i, j; j = 9 + i * 8; return j; }", "programa.mc");

        Ast.Function main = (Ast.Function) result.ast().declarations().getFirst();
        Ast.Assign assignment = (Ast.Assign) ((Ast.ExpressionStatement) main.body().statements().getFirst()).expression();
        Ast.Binary addition = (Ast.Binary) assignment.value();
        assertEquals("+", addition.operator());
        assertEquals("*", ((Ast.Binary) addition.right()).operator());
        assertEquals(1, main.span().start().line());
        assertEquals("programa.mc", main.span().sourceName());
    }

    @Test
    void rejectsEmptyProgram() {
        CompilationException exception = assertThrows(CompilationException.class,
                () -> compiler.compile("", "vacio.mc"));
        assertEquals(DiagnosticKind.SYNTACTIC, exception.diagnostic().kind());
    }

    @Test
    void programSpanEndsAtEofWithoutCountingItsDisplayText() {
        String source = "int main(void) { return 0; }\n";
        Ast.Program ast = compiler.compile(source, "posicion.mc").ast();
        assertEquals(source.length(), ast.span().end().offset());
        assertEquals(2, ast.span().end().line());
        assertEquals(1, ast.span().end().column());
    }

    @Test
    void subtractionIsLeftAssociativeAndGroupingChangesPrecedence() {
        Ast.Function main = (Ast.Function) compiler.compile(
                "int main(void) { return (9 - 3 - 1) * -2; }", "expr.mc")
                .ast().declarations().getFirst();
        Ast.Binary product = (Ast.Binary) ((Ast.Return) main.body().statements().getFirst()).value();
        Ast.Binary subtraction = (Ast.Binary) product.left();
        assertEquals("*", product.operator());
        assertEquals("-", subtraction.operator());
        assertEquals("-", ((Ast.Binary) subtraction.left()).operator());
        assertEquals("1", ((Ast.IntegerLiteral) subtraction.right()).text());
        assertEquals("-", ((Ast.Unary) product.right()).operator());
    }

    @Test
    void parsesPrototypeRecursionAndControlFlow() {
        String source = "int fact(int n); int fact(int n) { if (n <= 1) return 1; else return n * fact(n - 1); } int main(void) { return fact(5); }";
        Ast.Program ast = compiler.compile(source, "fact.mc").ast();
        assertEquals(3, ast.declarations().size());
        assertEquals(false, ((Ast.Function) ast.declarations().getFirst()).isDefinition());
        assertEquals(true, ((Ast.Function) ast.declarations().get(1)).isDefinition());
    }

    @Test
    void rejectsMissingSemicolonWithPosition() {
        CompilationException exception = assertThrows(CompilationException.class,
                () -> compiler.compile("int main(void) {\n return 1\n}", "mal.mc"));
        assertEquals(DiagnosticKind.SYNTACTIC, exception.diagnostic().kind());
        assertEquals(3, exception.diagnostic().span().start().line());
        assertEquals(27, exception.diagnostic().span().start().offset());
    }

    @Test
    void parsesVariadicPrototypeAndLoopStatements() {
        String source = "int printf(char *format, ...); int main(void) { int i; i = 0; while (i < 3) { if (i == 1) break; else continue; } return 0; }";
        Ast.Program ast = compiler.compile(source, "ciclo.mc").ast();
        Ast.Function printf = (Ast.Function) ast.declarations().getFirst();
        Ast.Function main = (Ast.Function) ast.declarations().get(1);
        assertEquals("char*", printf.parameters().getFirst().type());
        assertEquals(true, printf.variadic());
        Ast.While loop = (Ast.While) main.body().statements().get(1);
        Ast.If conditional = (Ast.If) ((Ast.Block) loop.body()).statements().getFirst();
        assertEquals(true, conditional.elseBranch() instanceof Ast.Continue);
    }

    @Test
    void elseBelongsToNearestIf() {
        Ast.Function main = (Ast.Function) compiler.compile(
                "int main(void) { if (1) if (2) return 1; else return 2; return 0; }", "if.mc")
                .ast().declarations().getFirst();
        Ast.If outer = (Ast.If) main.body().statements().getFirst();
        assertEquals(null, outer.elseBranch());
        assertEquals(true, ((Ast.If) outer.thenBranch()).elseBranch() instanceof Ast.Return);
    }

    @Test
    void antlrLexerStopsAtFirstUnexpectedCharacter() {
        CompilationException exception = assertThrows(
                CompilationException.class,
                () -> compiler.compile("@ #", "invalido.mc"));

        assertEquals(DiagnosticKind.LEXICAL, exception.diagnostic().kind());
        assertEquals(1, exception.diagnostic().span().start().line());
        assertEquals(1, exception.diagnostic().span().start().column());
    }
}

