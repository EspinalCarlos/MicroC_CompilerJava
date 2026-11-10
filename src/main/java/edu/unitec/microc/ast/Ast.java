package edu.unitec.microc.ast;

import edu.unitec.microc.diagnostics.SourceSpan;

import java.util.List;

public final class Ast {
    private Ast() {
    }

    public interface Node {
        SourceSpan span();
    }

    public record Program(List<Declaration> declarations, SourceSpan span) implements Node {
        public Program { declarations = List.copyOf(declarations); }
    }

    public sealed interface Declaration extends Node permits Variables, Function {}

    public record Variables(String type, List<String> names, SourceSpan span) implements Declaration {
        public Variables { names = List.copyOf(names); }
    }

    public record Parameter(String type, String name, SourceSpan span) implements Node {}

    public record Function(String returnType, String name, List<Parameter> parameters,
                           boolean variadic, Body body, SourceSpan span) implements Declaration {
        public Function { parameters = List.copyOf(parameters); }
        public boolean isDefinition() { return body != null; }
    }

    public record Body(List<Variables> declarations, List<Statement> statements,
                       SourceSpan span) implements Node {
        public Body {
            declarations = List.copyOf(declarations);
            statements = List.copyOf(statements);
        }
    }

    public sealed interface Statement extends Node
            permits ExpressionStatement, Return, While, If, Block, Break, Continue {}

    public record ExpressionStatement(Expression expression, SourceSpan span) implements Statement {}
    public record Return(Expression value, SourceSpan span) implements Statement {}
    public record While(Expression condition, Statement body, SourceSpan span) implements Statement {}
    public record If(Expression condition, Statement thenBranch, Statement elseBranch,
                     SourceSpan span) implements Statement {}
    public record Block(List<Statement> statements, SourceSpan span) implements Statement {
        public Block { statements = List.copyOf(statements); }
    }
    public record Break(SourceSpan span) implements Statement {}
    public record Continue(SourceSpan span) implements Statement {}

    public sealed interface Expression extends Node
            permits Name, IntegerLiteral, CharacterLiteral, StringLiteral, Unary, Binary, Assign, Call {}

    public record Name(String value, SourceSpan span) implements Expression {}
    public record IntegerLiteral(String text, SourceSpan span) implements Expression {}
    public record CharacterLiteral(String text, SourceSpan span) implements Expression {}
    public record StringLiteral(String text, SourceSpan span) implements Expression {}
    public record Unary(String operator, Expression operand, SourceSpan span) implements Expression {}
    public record Binary(String operator, Expression left, Expression right,
                         SourceSpan span) implements Expression {}
    public record Assign(Expression target, Expression value, SourceSpan span) implements Expression {}
    public record Call(String name, List<Expression> arguments, SourceSpan span) implements Expression {
        public Call { arguments = List.copyOf(arguments); }
    }
}
