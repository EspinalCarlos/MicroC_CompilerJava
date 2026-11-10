package edu.unitec.microc.ast;

import edu.unitec.microc.antlr.MicroCBaseVisitor;
import edu.unitec.microc.antlr.MicroCParser;
import java.util.List;

public final class ConstructorExpresionesAst extends MicroCBaseVisitor<ArbolSintactico.Expresion> {
    private final UbicacionesAst ubicaciones;

    public ConstructorExpresionesAst(String nombreFuente) {
        ubicaciones = new UbicacionesAst(nombreFuente);
    }

    @Override
    public ArbolSintactico.Expresion visitExpression(MicroCParser.ExpressionContext contexto) {
        ArbolSintactico.Expresion izquierda = visit(contexto.equalityExpression(0));
        return contexto.ASSIGN() == null ? izquierda : new ArbolSintactico.Asignacion(izquierda, visit(contexto.equalityExpression(1)), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Expresion visitEqualityExpression(MicroCParser.EqualityExpressionContext contexto) {
        ArbolSintactico.Expresion izquierda = visit(contexto.relationalExpression(0));
        if (contexto.relationalExpression().size() == 1) return izquierda;
        ArbolSintactico.Expresion derecha = visit(contexto.relationalExpression(1));
        return new ArbolSintactico.Binaria(contexto.getChild(1).getText(), izquierda, derecha, ubicaciones.rango(izquierda, derecha));
    }

    @Override
    public ArbolSintactico.Expresion visitRelationalExpression(MicroCParser.RelationalExpressionContext contexto) {
        ArbolSintactico.Expresion izquierda = visit(contexto.additiveExpression(0));
        if (contexto.additiveExpression().size() == 1) return izquierda;
        ArbolSintactico.Expresion derecha = visit(contexto.additiveExpression(1));
        return new ArbolSintactico.Binaria(contexto.getChild(1).getText(), izquierda, derecha, ubicaciones.rango(izquierda, derecha));
    }

    @Override
    public ArbolSintactico.Expresion visitAdditiveExpression(MicroCParser.AdditiveExpressionContext contexto) {
        ArbolSintactico.Expresion resultado = visit(contexto.multiplicativeExpression(0));
        for (int indice = 1; indice < contexto.multiplicativeExpression().size(); indice++) {
            ArbolSintactico.Expresion derecha = visit(contexto.multiplicativeExpression(indice));
            resultado = new ArbolSintactico.Binaria(contexto.getChild(2 * indice - 1).getText(), resultado, derecha, ubicaciones.rango(resultado, derecha));
        }
        return resultado;
    }

    @Override
    public ArbolSintactico.Expresion visitMultiplicativeExpression(MicroCParser.MultiplicativeExpressionContext contexto) {
        ArbolSintactico.Expresion resultado = visit(contexto.factor(0));
        for (int indice = 1; indice < contexto.factor().size(); indice++) {
            ArbolSintactico.Expresion derecha = visit(contexto.factor(indice));
            resultado = new ArbolSintactico.Binaria(contexto.getChild(2 * indice - 1).getText(), resultado, derecha, ubicaciones.rango(resultado, derecha));
        }
        return resultado;
    }

    @Override
    public ArbolSintactico.Unaria visitUnaryFactor(MicroCParser.UnaryFactorContext contexto) {
        return new ArbolSintactico.Unaria(contexto.getChild(0).getText(), visit(contexto.factor()), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Expresion visitGroupedFactor(MicroCParser.GroupedFactorContext contexto) {
        return visit(contexto.expression());
    }

    @Override
    public ArbolSintactico.Llamada visitCallFactor(MicroCParser.CallFactorContext contexto) {
        List<ArbolSintactico.Expresion> argumentos = contexto.arguments() == null ? List.of() :
                contexto.arguments().expression().stream().map(this::visit).map(ArbolSintactico.Expresion.class::cast).toList();
        return new ArbolSintactico.Llamada(contexto.IDENTIFIER().getText(), argumentos, ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.Nombre visitNameFactor(MicroCParser.NameFactorContext contexto) {
        return new ArbolSintactico.Nombre(contexto.getText(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.LiteralEntero visitIntegerFactor(MicroCParser.IntegerFactorContext contexto) {
        return new ArbolSintactico.LiteralEntero(contexto.getText(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.LiteralCaracter visitCharacterFactor(MicroCParser.CharacterFactorContext contexto) {
        return new ArbolSintactico.LiteralCaracter(contexto.getText(), ubicaciones.rango(contexto));
    }

    @Override
    public ArbolSintactico.LiteralCadena visitStringFactor(MicroCParser.StringFactorContext contexto) {
        return new ArbolSintactico.LiteralCadena(contexto.getText(), ubicaciones.rango(contexto));
    }
}
