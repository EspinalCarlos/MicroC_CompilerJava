package edu.unitec.microc.ui;

import org.junit.jupiter.api.Test;

import javax.swing.tree.DefaultMutableTreeNode;

import static org.junit.jupiter.api.Assertions.*;

class VistaAstTest {
    @Test
    void conectaCadaRamaEnElTexto() {
        var raiz = ejemplo();
        assertEquals("A\n├── D\n│   └── L\n└── M\n", VistaAst.texto(raiz));
    }

    private static DefaultMutableTreeNode ejemplo() {
        var raiz = new DefaultMutableTreeNode("A");
        var izquierda = new DefaultMutableTreeNode("D");
        izquierda.add(new DefaultMutableTreeNode("L"));
        raiz.add(izquierda);
        raiz.add(new DefaultMutableTreeNode("M"));
        return raiz;
    }
}
