package edu.unitec.microc.compiler;

import java.util.Objects;

public record CompilationResult(String sourceName, int tokenCount) {
    public CompilationResult {
        sourceName = Objects.requireNonNull(sourceName, "sourceName");
        if (tokenCount < 0) {
            throw new IllegalArgumentException("La cantidad de tokens no puede ser negativa.");
        }
    }
}

