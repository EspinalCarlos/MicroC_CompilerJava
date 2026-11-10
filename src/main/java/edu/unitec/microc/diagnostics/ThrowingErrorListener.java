package edu.unitec.microc.diagnostics;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import java.util.Objects;

public final class ThrowingErrorListener extends BaseErrorListener {
    private final String sourceName;
    private final DiagnosticKind kind;

    public ThrowingErrorListener(String sourceName, DiagnosticKind kind) {
        this.sourceName = Objects.requireNonNull(sourceName, "sourceName");
        this.kind = Objects.requireNonNull(kind, "kind");
    }

    @Override
    public void syntaxError(
            Recognizer<?, ?> recognizer,
            Object offendingSymbol,
            int line,
            int charPositionInLine,
            String message,
            RecognitionException exception) {
        int offset = offendingSymbol instanceof Token token
                ? Math.max(0, token.getStartIndex()) : Math.max(0, recognizer.getInputStream().index());
        SourcePosition position = new SourcePosition(line, charPositionInLine + 1, offset);
        Diagnostic diagnostic = new Diagnostic(
                kind,
                SourceSpan.point(sourceName, position),
                message);
        throw new CompilationException(diagnostic);
    }
}

