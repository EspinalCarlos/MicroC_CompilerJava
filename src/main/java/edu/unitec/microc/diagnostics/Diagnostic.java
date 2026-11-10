package edu.unitec.microc.diagnostics;

import java.util.Objects;

public record Diagnostic(DiagnosticKind kind, SourceSpan span, String message) {
    public Diagnostic {
        kind = Objects.requireNonNull(kind, "kind");
        span = Objects.requireNonNull(span, "span");
        message = Objects.requireNonNull(message, "message").strip();
        if (message.isEmpty()) {
            throw new IllegalArgumentException("El diagnóstico debe contener una descripción.");
        }
    }
}

