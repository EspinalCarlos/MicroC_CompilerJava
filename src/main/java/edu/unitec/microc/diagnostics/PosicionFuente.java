package edu.unitec.microc.diagnostics;

public record PosicionFuente(int linea, int columna, int desplazamiento) {
    public PosicionFuente {
        if (linea < 1) {
            throw new IllegalArgumentException("La línea debe ser mayor o igual a 1.");
        }
        if (columna < 1) {
            throw new IllegalArgumentException("La columna debe ser mayor o igual a 1.");
        }
        if (desplazamiento < 0) {
            throw new IllegalArgumentException("El desplazamiento no puede ser negativo.");
        }
    }

    public static PosicionFuente inicio() {
        return new PosicionFuente(1, 1, 0);
    }
}

