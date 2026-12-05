package edu.unitec.microc.diagnostics;

public enum ClaseDiagnostico {
    LEXICAL("léxico"),
    SYNTACTIC("sintáctico"),
    SEMANTIC("semántico"),
    LLVM("LLVM"),
    IO("entrada/salida"),
    INTERNAL("interno");

    private final String nombreVisible;

    ClaseDiagnostico(String nombreVisible) {
        this.nombreVisible = nombreVisible;
    }

    public String nombreVisible() {
        return nombreVisible;
    }
}

