package edu.unitec.microc.ast;

import edu.unitec.microc.diagnostics.PosicionFuente;
import edu.unitec.microc.diagnostics.RangoFuente;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;

final class UbicacionesAst {
    private final String nombreFuente;

    UbicacionesAst(String nombreFuente) {
        this.nombreFuente = nombreFuente;
    }

    RangoFuente rango(ParserRuleContext contexto) {
        Token primero = contexto.getStart();
        Token ultimo = contexto.getStop();
        PosicionFuente inicio = new PosicionFuente(primero.getLine(), primero.getCharPositionInLine() + 1, primero.getStartIndex());
        PosicionFuente fin = new PosicionFuente(ultimo.getLine(), ultimo.getCharPositionInLine() + (ultimo.getType() == Token.EOF ? 0 : ultimo.getText().codePointCount(0, ultimo.getText().length())) + 1,
                ultimo.getStopIndex() + 1);
        return new RangoFuente(nombreFuente, inicio, fin);
    }

    RangoFuente rango(ArbolSintactico.Nodo izquierda, ArbolSintactico.Nodo derecha) {
        return new RangoFuente(nombreFuente, izquierda.rango().inicio(), derecha.rango().fin());
    }

}
