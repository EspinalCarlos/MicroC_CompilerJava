package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.CompilationException;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MicroCCompilerTest {
    private final MicroCCompiler compiler = new MicroCCompiler();

    @Test
    void antlrPipelineAcceptsEmptyInput() {
        CompilationResult result = compiler.compile("\n\t", "vacio.mc");

        assertEquals("vacio.mc", result.sourceName());
        assertEquals(0, result.tokenCount());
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

