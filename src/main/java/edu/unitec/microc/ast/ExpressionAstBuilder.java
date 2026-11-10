package edu.unitec.microc.ast;

import edu.unitec.microc.antlr.MicroCBaseVisitor;
import edu.unitec.microc.antlr.MicroCParser;
import java.util.List;

public final class ExpressionAstBuilder extends MicroCBaseVisitor<Ast.Expression> {
    private final AstLocations locations;

    public ExpressionAstBuilder(String sourceName) {
        locations = new AstLocations(sourceName);
    }

    @Override
    public Ast.Expression visitExpression(MicroCParser.ExpressionContext ctx) {
        Ast.Expression left = visit(ctx.equalityExpression(0));
        return ctx.ASSIGN() == null ? left : new Ast.Assign(left, visit(ctx.equalityExpression(1)), locations.span(ctx));
    }

    @Override
    public Ast.Expression visitEqualityExpression(MicroCParser.EqualityExpressionContext ctx) {
        Ast.Expression left = visit(ctx.relationalExpression(0));
        if (ctx.relationalExpression().size() == 1) return left;
        Ast.Expression right = visit(ctx.relationalExpression(1));
        return new Ast.Binary(ctx.getChild(1).getText(), left, right, locations.span(left, right));
    }

    @Override
    public Ast.Expression visitRelationalExpression(MicroCParser.RelationalExpressionContext ctx) {
        Ast.Expression left = visit(ctx.additiveExpression(0));
        if (ctx.additiveExpression().size() == 1) return left;
        Ast.Expression right = visit(ctx.additiveExpression(1));
        return new Ast.Binary(ctx.getChild(1).getText(), left, right, locations.span(left, right));
    }

    @Override
    public Ast.Expression visitAdditiveExpression(MicroCParser.AdditiveExpressionContext ctx) {
        Ast.Expression result = visit(ctx.multiplicativeExpression(0));
        for (int i = 1; i < ctx.multiplicativeExpression().size(); i++) {
            Ast.Expression right = visit(ctx.multiplicativeExpression(i));
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result, right, locations.span(result, right));
        }
        return result;
    }

    @Override
    public Ast.Expression visitMultiplicativeExpression(MicroCParser.MultiplicativeExpressionContext ctx) {
        Ast.Expression result = visit(ctx.factor(0));
        for (int i = 1; i < ctx.factor().size(); i++) {
            Ast.Expression right = visit(ctx.factor(i));
            result = new Ast.Binary(ctx.getChild(2 * i - 1).getText(), result, right, locations.span(result, right));
        }
        return result;
    }

    @Override
    public Ast.Unary visitUnaryFactor(MicroCParser.UnaryFactorContext ctx) {
        return new Ast.Unary(ctx.getChild(0).getText(), visit(ctx.factor()), locations.span(ctx));
    }

    @Override
    public Ast.Expression visitGroupedFactor(MicroCParser.GroupedFactorContext ctx) {
        return visit(ctx.expression());
    }

    @Override
    public Ast.Call visitCallFactor(MicroCParser.CallFactorContext ctx) {
        List<Ast.Expression> args = ctx.arguments() == null ? List.of() :
                ctx.arguments().expression().stream().map(this::visit).map(Ast.Expression.class::cast).toList();
        return new Ast.Call(ctx.IDENTIFIER().getText(), args, locations.span(ctx));
    }

    @Override
    public Ast.Name visitNameFactor(MicroCParser.NameFactorContext ctx) {
        return new Ast.Name(ctx.getText(), locations.span(ctx));
    }

    @Override
    public Ast.IntegerLiteral visitIntegerFactor(MicroCParser.IntegerFactorContext ctx) {
        return new Ast.IntegerLiteral(ctx.getText(), locations.span(ctx));
    }

    @Override
    public Ast.CharacterLiteral visitCharacterFactor(MicroCParser.CharacterFactorContext ctx) {
        return new Ast.CharacterLiteral(ctx.getText(), locations.span(ctx));
    }

    @Override
    public Ast.StringLiteral visitStringFactor(MicroCParser.StringFactorContext ctx) {
        return new Ast.StringLiteral(ctx.getText(), locations.span(ctx));
    }
}
