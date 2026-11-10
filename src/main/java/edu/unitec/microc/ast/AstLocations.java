package edu.unitec.microc.ast;

import edu.unitec.microc.diagnostics.SourcePosition;
import edu.unitec.microc.diagnostics.SourceSpan;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;

final class AstLocations {
    private final String sourceName;

    AstLocations(String sourceName) {
        this.sourceName = sourceName;
    }

    SourceSpan span(ParserRuleContext context) {
        Token first = context.getStart();
        Token last = context.getStop();
        SourcePosition start = new SourcePosition(first.getLine(), first.getCharPositionInLine() + 1, first.getStartIndex());
        SourcePosition end = new SourcePosition(last.getLine(), last.getCharPositionInLine() + (last.getType() == Token.EOF ? 0 : last.getText().codePointCount(0, last.getText().length())) + 1,
                last.getStopIndex() + 1);
        return new SourceSpan(sourceName, start, end);
    }

    SourceSpan span(Ast.Node left, Ast.Node right) {
        return new SourceSpan(sourceName, left.span().start(), right.span().end());
    }

}
