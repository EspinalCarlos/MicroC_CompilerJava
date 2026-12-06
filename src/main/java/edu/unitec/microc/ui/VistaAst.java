package edu.unitec.microc.ui;

import edu.unitec.microc.ast.ArbolSintactico.Nodo;

import javax.swing.tree.DefaultMutableTreeNode;
import java.lang.reflect.RecordComponent;
import java.util.List;

final class VistaAst {
    private VistaAst() {}

    static DefaultMutableTreeNode arbol(Nodo nodo) {
        var raiz = new DefaultMutableTreeNode(nodo.getClass().getSimpleName());
        for (RecordComponent campo : nodo.getClass().getRecordComponents()) {
            if (campo.getName().equals("rango")) continue;
            try {
                agregar(raiz, campo.getName(), campo.getAccessor().invoke(nodo));
            } catch (ReflectiveOperationException excepcion) {
                throw new IllegalStateException("No se pudo leer el AST", excepcion);
            }
        }
        return raiz;
    }

    private static void agregar(DefaultMutableTreeNode padre, String nombre, Object valor) {
        if (valor == null) return;
        if (valor instanceof Nodo nodo) {
            var hijo = arbol(nodo);
            hijo.setUserObject(nombre + ": " + hijo.getUserObject());
            padre.add(hijo);
        } else if (valor instanceof List<?> lista) {
            if (lista.isEmpty()) return;
            var grupo = new DefaultMutableTreeNode(nombre);
            for (Object elemento : lista) {
                grupo.add(elemento instanceof Nodo nodo ? arbol(nodo) : new DefaultMutableTreeNode(elemento));
            }
            padre.add(grupo);
        } else {
            padre.add(new DefaultMutableTreeNode(nombre + ": " + valor));
        }
    }

    static String texto(DefaultMutableTreeNode raiz) {
        var texto = new StringBuilder();
        escribir(raiz, 0, texto);
        return texto.toString();
    }

    private static void escribir(DefaultMutableTreeNode nodo, int nivel, StringBuilder texto) {
        texto.append("  ".repeat(nivel)).append(nodo.getUserObject()).append('\n');
        for (int indice = 0; indice < nodo.getChildCount(); indice++) {
            escribir((DefaultMutableTreeNode) nodo.getChildAt(indice), nivel + 1, texto);
        }
    }
}
