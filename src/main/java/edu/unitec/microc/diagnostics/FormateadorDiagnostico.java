package edu.unitec.microc.diagnostics;

public final class FormateadorDiagnostico {
    private FormateadorDiagnostico() {
    }

    public static String format(Diagnostico diagnostico) {
        PosicionFuente posicion = diagnostico.rango().inicio();
        return "%s:%d:%d: error[%s]: %s".formatted(
                diagnostico.rango().nombreFuente(),
                posicion.linea(),
                posicion.columna(),
                diagnostico.clase().nombreVisible(),
                diagnostico.mensaje());
    }
}

