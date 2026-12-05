package edu.unitec.microc.ast;

import edu.unitec.microc.antlr.MicroCBaseVisitor;
import edu.unitec.microc.antlr.MicroCParser;
import edu.unitec.microc.diagnostics.RangoFuente;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.List;

public final class ConstructorAst extends MicroCBaseVisitor<ArbolSintactico.Nodo> {
    private final UbicacionesAst ubicaciones;
    private final ConstructorExpresionesAst expresiones;

    public ConstructorAst(String nombreFuente) {
        ubicaciones = new UbicacionesAst(nombreFuente);
        expresiones = new ConstructorExpresionesAst(nombreFuente);
    }

    @Override
    public ArbolSintactico.Programa visitCompilationUnit(MicroCParser.CompilationUnitContext contexto) {
        return new ArbolSintactico.Programa(contexto.externalDeclaration().stream().map(this::visit).map(ArbolSintactico.Declaracion.class::cast).toList(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Funcion visitFunctionDefinition(MicroCParser.FunctionDefinitionContext contexto) {
        var parametros = contexto.definitionParameters().scalarParameter().stream()
                .map(this::visitScalarParameter).toList();
        return new ArbolSintactico.Funcion(contexto.returnType().getText(), contexto.IDENTIFIER().getText(),
                parametros, false, visitFunctionBody(contexto.functionBody()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Funcion visitFunctionPrototype(MicroCParser.FunctionPrototypeContext contexto) {
        return funcion(contexto.functionHeader(), null, ubicaciones.rango(contexto));
    }

    private ArbolSintactico.Funcion funcion(MicroCParser.FunctionHeaderContext cabecera, ArbolSintactico.Cuerpo cuerpo, RangoFuente ubicacion) {
        var parametros = cabecera.parameters();
        List<ArbolSintactico.Parametro> argumentos = parametros.parameter().stream().map(this::visit).map(ArbolSintactico.Parametro.class::cast).toList();
        return new ArbolSintactico.Funcion(cabecera.returnType().getText(), cabecera.IDENTIFIER().getText(), argumentos,
                parametros.ELLIPSIS() != null, cuerpo, ubicacion);
    }

    @Override
    public ArbolSintactico.Variables visitGlobalVariable(MicroCParser.GlobalVariableContext contexto) {
        return (ArbolSintactico.Variables) visit(contexto.variableDeclaration());
    }

    @Override
    public ArbolSintactico.Parametro visitParameter(MicroCParser.ParameterContext contexto) {
        if (contexto.scalarParameter() != null) return visitScalarParameter(contexto.scalarParameter());
        return new ArbolSintactico.Parametro("char*", contexto.IDENTIFIER().getText(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Parametro visitScalarParameter(MicroCParser.ScalarParameterContext contexto) {
        return new ArbolSintactico.Parametro(contexto.type().getText(), contexto.IDENTIFIER().getText(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Variables visitVariableDeclaration(MicroCParser.VariableDeclarationContext contexto) {
        return new ArbolSintactico.Variables(contexto.type().getText(), contexto.IDENTIFIER().stream().map(TerminalNode::getText).toList(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Cuerpo visitFunctionBody(MicroCParser.FunctionBodyContext contexto) {
        return new ArbolSintactico.Cuerpo(contexto.variableDeclaration().stream().map(this::visit).map(ArbolSintactico.Variables.class::cast).toList(),
                contexto.statement().stream().map(this::visit).map(ArbolSintactico.Sentencia.class::cast).toList(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.SentenciaExpresion visitExpressionStatement(MicroCParser.ExpressionStatementContext contexto) {
        return new ArbolSintactico.SentenciaExpresion(expresiones.visit(contexto.expression()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Retorno visitReturnStatement(MicroCParser.ReturnStatementContext contexto) {
        return new ArbolSintactico.Retorno(contexto.expression() == null ? null : expresiones.visit(contexto.expression()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Mientras visitWhileStatement(MicroCParser.WhileStatementContext contexto) {
        return new ArbolSintactico.Mientras(expresiones.visit(contexto.expression()), (ArbolSintactico.Sentencia) visit(contexto.statement()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.RepetirHasta visitRepeatStatement(MicroCParser.RepeatStatementContext contexto) {
        return new ArbolSintactico.RepetirHasta((ArbolSintactico.Sentencia) visit(contexto.statement()),
                expresiones.visit(contexto.expression()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Condicional visitIfStatement(MicroCParser.IfStatementContext contexto) {
        return new ArbolSintactico.Condicional(expresiones.visit(contexto.expression()), (ArbolSintactico.Sentencia) visit(contexto.statement(0)),
                contexto.statement().size() == 2 ? (ArbolSintactico.Sentencia) visit(contexto.statement(1)) : null, ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Bloque visitBlockStatement(MicroCParser.BlockStatementContext contexto) {
        return new ArbolSintactico.Bloque(contexto.statement().stream().map(this::visit).map(ArbolSintactico.Sentencia.class::cast).toList(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Interrupcion visitBreakStatement(MicroCParser.BreakStatementContext contexto) {
        return new ArbolSintactico.Interrupcion(ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Continuacion visitContinueStatement(MicroCParser.ContinueStatementContext contexto) {
        return new ArbolSintactico.Continuacion(ubicaciones.rango(contexto));
    }

}
