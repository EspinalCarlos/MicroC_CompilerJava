package edu.unitec.microc.diagnostics;

public enum DiagnosticKind {
    LEXICAL("léxico"),
    SYNTACTIC("sintáctico"),
    SEMANTIC("semántico"),
    IO("entrada/salida"),
    INTERNAL("interno");

    private final String displayName;

    DiagnosticKind(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}

