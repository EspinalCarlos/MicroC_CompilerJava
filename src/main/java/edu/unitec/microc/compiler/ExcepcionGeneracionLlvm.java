package edu.unitec.microc.compiler;

import edu.unitec.microc.diagnostics.RangoFuente;

public final class ExcepcionGeneracionLlvm extends RuntimeException {
    private final RangoFuente rango;

    public ExcepcionGeneracionLlvm(RangoFuente rango, String mensaje) {
        super(mensaje);
        this.rango = rango;
    }

    public RangoFuente rango() {
        return rango;
    }
}
