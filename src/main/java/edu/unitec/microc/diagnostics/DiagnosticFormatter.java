package edu.unitec.microc.diagnostics;

public final class DiagnosticFormatter {
    private DiagnosticFormatter() {
    }

    public static String format(Diagnostic diagnostic) {
        SourcePosition position = diagnostic.span().start();
        return "%s:%d:%d: error[%s]: %s".formatted(
                diagnostic.span().sourceName(),
                position.line(),
                position.column(),
                diagnostic.kind().displayName(),
                diagnostic.message());
    }
}

