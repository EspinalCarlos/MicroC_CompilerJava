package edu.unitec.microc.compiler;

import edu.unitec.microc.antlr.MicroCParser;
import edu.unitec.microc.antlr.ValidatingMicroCLexer;
import edu.unitec.microc.ast.AstBuilder;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import edu.unitec.microc.diagnostics.ThrowingErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.util.Objects;

public final class MicroCCompiler {
    public CompilationResult compile(String source, String sourceName) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(sourceName, "sourceName");

        ValidatingMicroCLexer lexer = new ValidatingMicroCLexer(CharStreams.fromString(source, sourceName));
        lexer.removeErrorListeners();
        lexer.addErrorListener(new ThrowingErrorListener(sourceName, DiagnosticKind.LEXICAL));

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        MicroCParser parser = new MicroCParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(new ThrowingErrorListener(sourceName, DiagnosticKind.SYNTACTIC));
        var tree = parser.compilationUnit();

        tokens.fill();
        int tokenCountWithoutEof = Math.max(0, tokens.size() - 1);
        return new CompilationResult(sourceName, tokenCountWithoutEof, new AstBuilder(sourceName).visitCompilationUnit(tree));
    }
}

