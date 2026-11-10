package edu.unitec.microc.diagnostics;

public record SourcePosition(int line, int column, int offset) {
    public SourcePosition {
        if (line < 1) {
            throw new IllegalArgumentException("La línea debe ser mayor o igual a 1.");
        }
        if (column < 1) {
            throw new IllegalArgumentException("La columna debe ser mayor o igual a 1.");
        }
        if (offset < 0) {
            throw new IllegalArgumentException("El desplazamiento no puede ser negativo.");
        }
    }

    public static SourcePosition start() {
        return new SourcePosition(1, 1, 0);
    }
}

