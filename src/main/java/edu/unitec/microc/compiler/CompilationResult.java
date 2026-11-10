package edu.unitec.microc.compiler;

import java.util.Objects;
import edu.unitec.microc.ast.Ast;

public record CompilationResult(String sourceName, int tokenCount, Ast.Program ast) {
    public CompilationResult {
        sourceName = Objects.requireNonNull(sourceName, "sourceName");
        ast = Objects.requireNonNull(ast, "ast");
        if (tokenCount < 0) {
            throw new IllegalArgumentException("La cantidad de tokens no puede ser negativa.");
        }
    }
}

