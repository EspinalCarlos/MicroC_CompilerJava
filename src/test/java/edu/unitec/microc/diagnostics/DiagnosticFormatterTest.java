package edu.unitec.microc.diagnostics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiagnosticFormatterTest {
    @Test
    void includesSourceLineColumnKindAndDescription() {
        Diagnostic diagnostic = new Diagnostic(
                DiagnosticKind.SEMANTIC,
                SourceSpan.point("programa.mc", new SourcePosition(4, 7, 22)),
                "identificador no declarado");

        assertEquals(
                "programa.mc:4:7: error[semántico]: identificador no declarado",
                DiagnosticFormatter.format(diagnostic));
    }
}

