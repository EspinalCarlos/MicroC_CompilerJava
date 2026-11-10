package edu.unitec.microc.ast;

import edu.unitec.microc.antlr.MicroCBaseVisitor;
import edu.unitec.microc.antlr.MicroCParser;
import edu.unitec.microc.diagnostics.SourceSpan;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.List;

public final class AstBuilder extends MicroCBaseVisitor<Ast.Node> {
    private final AstLocations locations;
    private final ExpressionAstBuilder expressions;

    public AstBuilder(String sourceName) {
        locations = new AstLocations(sourceName);
        expressions = new ExpressionAstBuilder(sourceName);
    }

    @Override
    public Ast.Program visitCompilationUnit(MicroCParser.CompilationUnitContext ctx) {
        return new Ast.Program(ctx.externalDeclaration().stream().map(this::visit).map(Ast.Declaration.class::cast).toList(), locations.span(ctx));
    }

    @Override
    public Ast.Function visitFunctionDefinition(MicroCParser.FunctionDefinitionContext ctx) {
        return function(ctx.functionHeader(), (Ast.Body) visit(ctx.functionBody()), locations.span(ctx));
    }

    @Override
    public Ast.Function visitFunctionPrototype(MicroCParser.FunctionPrototypeContext ctx) {
        return function(ctx.functionHeader(), null, locations.span(ctx));
    }

    private Ast.Function function(MicroCParser.FunctionHeaderContext header, Ast.Body body, SourceSpan location) {
        var parameters = header.parameters();
        List<Ast.Parameter> args = parameters.parameter().stream().map(this::visit).map(Ast.Parameter.class::cast).toList();
        return new Ast.Function(header.returnType().getText(), header.IDENTIFIER().getText(), args,
                parameters.ELLIPSIS() != null, body, location);
    }

    @Override
    public Ast.Variables visitGlobalVariable(MicroCParser.GlobalVariableContext ctx) {
        return (Ast.Variables) visit(ctx.variableDeclaration());
    }

    @Override
    public Ast.Parameter visitParameter(MicroCParser.ParameterContext ctx) {
        return new Ast.Parameter(ctx.type().getText() + (ctx.STAR() == null ? "" : "*"), ctx.IDENTIFIER().getText(), locations.span(ctx));
    }

    @Override
    public Ast.Variables visitVariableDeclaration(MicroCParser.VariableDeclarationContext ctx) {
        return new Ast.Variables(ctx.type().getText(), ctx.IDENTIFIER().stream().map(TerminalNode::getText).toList(), locations.span(ctx));
    }

    @Override
    public Ast.Body visitFunctionBody(MicroCParser.FunctionBodyContext ctx) {
        return new Ast.Body(ctx.variableDeclaration().stream().map(this::visit).map(Ast.Variables.class::cast).toList(),
                ctx.statement().stream().map(this::visit).map(Ast.Statement.class::cast).toList(), locations.span(ctx));
    }

    @Override
    public Ast.ExpressionStatement visitExpressionStatement(MicroCParser.ExpressionStatementContext ctx) {
        return new Ast.ExpressionStatement(expressions.visit(ctx.expression()), locations.span(ctx));
    }

    @Override
    public Ast.Return visitReturnStatement(MicroCParser.ReturnStatementContext ctx) {
        return new Ast.Return(ctx.expression() == null ? null : expressions.visit(ctx.expression()), locations.span(ctx));
    }

    @Override
    public Ast.While visitWhileStatement(MicroCParser.WhileStatementContext ctx) {
        return new Ast.While(expressions.visit(ctx.expression()), (Ast.Statement) visit(ctx.statement()), locations.span(ctx));
    }

    @Override
    public Ast.If visitIfStatement(MicroCParser.IfStatementContext ctx) {
        return new Ast.If(expressions.visit(ctx.expression()), (Ast.Statement) visit(ctx.statement(0)),
                ctx.statement().size() == 2 ? (Ast.Statement) visit(ctx.statement(1)) : null, locations.span(ctx));
    }

    @Override
    public Ast.Block visitBlockStatement(MicroCParser.BlockStatementContext ctx) {
        return new Ast.Block(ctx.statement().stream().map(this::visit).map(Ast.Statement.class::cast).toList(), locations.span(ctx));
    }

    @Override
    public Ast.Break visitBreakStatement(MicroCParser.BreakStatementContext ctx) {
        return new Ast.Break(locations.span(ctx));
    }

    @Override
    public Ast.Continue visitContinueStatement(MicroCParser.ContinueStatementContext ctx) {
        return new Ast.Continue(locations.span(ctx));
    }

}
