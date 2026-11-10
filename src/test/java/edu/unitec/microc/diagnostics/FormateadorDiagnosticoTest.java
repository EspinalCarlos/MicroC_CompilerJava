package edu.unitec.microc.diagnostics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormateadorDiagnosticoTest {
    @Test
    void includesSourceLineColumnKindAndDescription() {
        Diagnostico diagnostico = new Diagnostico(
                ClaseDiagnostico.SEMANTIC,
                RangoFuente.point("programa.mc", new PosicionFuente(4, 7, 22)),
                "identificador no declarado");

        assertEquals(
                "programa.mc:4:7: error[semántico]: identificador no declarado",
                FormateadorDiagnostico.format(diagnostico));
    }
}

