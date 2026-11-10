package edu.unitec.microc.diagnostics;

import java.util.Objects;

public record RangoFuente(String nombreFuente, PosicionFuente inicio, PosicionFuente fin) {
    public RangoFuente {
        nombreFuente = Objects.requireNonNull(nombreFuente, "sourceName");
        inicio = Objects.requireNonNull(inicio, "start");
        fin = Objects.requireNonNull(fin, "end");
        if (fin.desplazamiento() < inicio.desplazamiento()) {
            throw new IllegalArgumentException("El final del rango no puede preceder al inicio.");
        }
    }

    public static RangoFuente point(String nombreFuente, PosicionFuente posicion) {
        return new RangoFuente(nombreFuente, posicion, posicion);
    }
}

