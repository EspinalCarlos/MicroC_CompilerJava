package edu.unitec.microc.diagnostics;

import java.util.Objects;

public final class CompilationException extends RuntimeException {
    private final Diagnostic diagnostic;

    public CompilationException(Diagnostic diagnostic) {
        super(DiagnosticFormatter.format(Objects.requireNonNull(diagnostic, "diagnostic")));
        this.diagnostic = diagnostic;
    }

    public Diagnostic diagnostic() {
        return diagnostic;
    }
}

