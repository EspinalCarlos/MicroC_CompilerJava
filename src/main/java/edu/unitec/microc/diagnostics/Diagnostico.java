package edu.unitec.microc.diagnostics;

import java.util.Objects;

public record Diagnostico(ClaseDiagnostico clase, RangoFuente rango, String mensaje) {
    public Diagnostico {
        clase = Objects.requireNonNull(clase, "kind");
        rango = Objects.requireNonNull(rango, "span");
        mensaje = Objects.requireNonNull(mensaje, "message").strip();
        if (mensaje.isEmpty()) {
            throw new IllegalArgumentException("El diagnóstico debe contener una descripción.");
        }
    }
}

