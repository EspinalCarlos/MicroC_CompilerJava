package edu.unitec.microc.diagnostics;

import java.util.Objects;

public final class ExcepcionCompilacion extends RuntimeException {
    private final Diagnostico diagnostico;

    public ExcepcionCompilacion(Diagnostico diagnostico) {
        super(FormateadorDiagnostico.format(Objects.requireNonNull(diagnostico, "diagnostic")));
        this.diagnostico = diagnostico;
    }

    public Diagnostico diagnostico() {
        return diagnostico;
    }
}

