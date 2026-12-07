package edu.unitec.microc.ui;

import edu.unitec.microc.antlr.MicroCParser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;

import javax.swing.tree.DefaultMutableTreeNode;

final class VistaAst {
    private VistaAst() {}

    static DefaultMutableTreeNode arbol(ParseTree nodo) {
        String nombre = nodo instanceof ParserRuleContext contexto
                ? MicroCParser.ruleNames[contexto.getRuleIndex()] : nodo.getText();
        var raiz = new DefaultMutableTreeNode(nombre);
        for (int indice = 0; indice < nodo.getChildCount(); indice++) {
            raiz.add(arbol(nodo.getChild(indice)));
        }
        return raiz;
    }

    static String texto(DefaultMutableTreeNode raiz) {
        var texto = new StringBuilder(etiqueta(raiz)).append('\n');
        escribirHijos(raiz, "", texto);
        return texto.toString();
    }

    static String etiqueta(DefaultMutableTreeNode nodo) {
        return nodo.toString().replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }

    private static void escribirHijos(DefaultMutableTreeNode nodo, String prefijo, StringBuilder texto) {
        for (int indice = 0; indice < nodo.getChildCount(); indice++) {
            var hijo = (DefaultMutableTreeNode) nodo.getChildAt(indice);
            boolean ultimo = indice == nodo.getChildCount() - 1;
            texto.append(prefijo).append(ultimo ? "└── " : "├── ").append(etiqueta(hijo)).append('\n');
            escribirHijos(hijo, prefijo + (ultimo ? "    " : "│   "), texto);
        }
    }
}
